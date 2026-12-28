package com.aftts.tts.tinyvoca;

import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OnnxJavaType;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import java.io.File;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Offline Tiny-voca CPU inference for the two supported pinned model signatures. */
public final class TinyVocaSession implements AutoCloseable {
    public static final int SAMPLE_RATE = 24000;
    public static final int MAX_TOKENS = 480;
    private static final int AUDIO_LIMIT = SAMPLE_RATE * 45;
    private static final long MODEL_LIMIT = 96L * 1024 * 1024;
    private static final Set<String> INPUTS = new HashSet<>(Arrays.asList(
        "tokens", "stress", "voice", "speed"));
    private final OrtEnvironment runtime;
    private final OrtSession model;
    private final int alphabet, speakers;
    private final boolean shift, range;
    private final Object running = new Object();
    private OrtSession.RunOptions active;
    private boolean closed;

    public interface Sink {
        void start(int sampleRate);
        boolean write(byte[] pcm, int length);
        boolean stopped();
    }

    /** Caller must verify the model's publisher, pinned content digest and license before opening it. */
    public TinyVocaSession(File onnx, int alphabet, int speakers) throws OrtException, IOException {
        if (!onnx.isFile() || onnx.length() < 1 || onnx.length() > MODEL_LIMIT || alphabet < 8 || alphabet > 8192
                || speakers < 1 || speakers > 4096) throw new IOException("Invalid model metadata");
        this.alphabet = alphabet;
        this.speakers = speakers;
        runtime = OrtEnvironment.getEnvironment();
        try (OrtSession.SessionOptions opt = new OrtSession.SessionOptions()) {
            opt.setIntraOpNumThreads(Math.min(3, Math.max(1, Runtime.getRuntime().availableProcessors()/2)));
            opt.setInterOpNumThreads(1);
            opt.addConfigEntry("session.intra_op.allow_spinning", "0");
            model = runtime.createSession(onnx.getAbsolutePath(), opt);
        }
        try {
            Map<String, NodeInfo> inputs = model.getInputInfo();
            Set<String> actual=new HashSet<>(inputs.keySet());
            shift=actual.remove("pitch_shift");range=actual.remove("pitch_range");
            if (!INPUTS.equals(actual)) throw new IOException("Unsupported Tiny-voca tensor signature");
            validate(inputs.get("tokens"), OnnxJavaType.INT64, 2);
            validate(inputs.get("stress"), OnnxJavaType.INT64, 2);
            validate(inputs.get("voice"), OnnxJavaType.INT64, 1);
            validate(inputs.get("speed"),OnnxJavaType.FLOAT,1);
            if(shift)validate(inputs.get("pitch_shift"),OnnxJavaType.FLOAT,1);
            if(range)validate(inputs.get("pitch_range"),OnnxJavaType.FLOAT,1);
            validate(model.getOutputInfo().get("audio"), OnnxJavaType.FLOAT, 2);
        } catch (OrtException | IOException e) { model.close(); throw e; }
    }

    private static void validate(NodeInfo n, OnnxJavaType type, int rank) throws IOException {
        if (n == null || !(n.getInfo() instanceof TensorInfo)) throw new IOException("Missing Tiny-voca tensor");
        TensorInfo t = (TensorInfo) n.getInfo();
        if (t.type != type || t.getShape().length != rank) throw new IOException("Invalid Tiny-voca tensor format");
    }

    public synchronized void synthesize(long[] tokens, long[] stress, int speaker, float rate, Sink sink)
            throws IOException, OrtException {
        if (closed) throw new IOException("Tiny-voca session closed");
        if (tokens == null || stress == null || tokens.length != stress.length || tokens.length < 2
                || tokens.length > MAX_TOKENS || speaker < 0 || speaker >= speakers) throw new IOException("Invalid Tiny-voca request");
        for (int i = 0; i < tokens.length; i++)
            if (tokens[i] < 0 || tokens[i] >= alphabet || stress[i] < 0 || stress[i] > 2) throw new IOException("Invalid token or stress");
        if (sink.stopped()) return;
        final float speed = Float.isFinite(rate) ? Math.max(.75f, Math.min(1.4f, rate)) : 1f;
        try (OnnxTensor t = OnnxTensor.createTensor(runtime, new long[][]{tokens});
             OnnxTensor s = OnnxTensor.createTensor(runtime, new long[][]{stress});
             OnnxTensor v = OnnxTensor.createTensor(runtime, new long[]{speaker});
             OnnxTensor a = OnnxTensor.createTensor(runtime, new float[]{speed});
             OnnxTensor b = OnnxTensor.createTensor(runtime, new float[]{0f});
             OnnxTensor c = OnnxTensor.createTensor(runtime, new float[]{1f});
             OrtSession.RunOptions options = new OrtSession.RunOptions()) {
            Map<String,OnnxTensor> data = new LinkedHashMap<>();
            data.put("tokens",t); data.put("stress",s); data.put("voice",v); data.put("speed",a);
            if(shift)data.put("pitch_shift",b); if(range)data.put("pitch_range",c);
            synchronized(running) { if (sink.stopped()) return; active=options; }
            try (OrtSession.Result result = model.run(data, java.util.Collections.singleton("audio"), options)) {
                OnnxValue value=result.get("audio").orElseThrow(()->new IOException("No Tiny-voca audio"));
                if (!(value instanceof OnnxTensor)) throw new IOException("Invalid Tiny-voca output");
                OnnxTensor audio=(OnnxTensor)value;
                TensorInfo shape=audio.getInfo();
                if (shape.getNumElements()<1 || shape.getNumElements()>AUDIO_LIMIT) throw new IOException("Invalid audio length");
                FloatBuffer samples=audio.getFloatBuffer();
                if (samples==null) throw new IOException("No floating-point audio");
                if (sink.stopped()) return;
                sink.start(SAMPLE_RATE);
                byte[] pcm=new byte[4096];
                while(samples.hasRemaining()&&!sink.stopped()) {
                    int n=Math.min(pcm.length/2,samples.remaining());
                    for(int i=0;i<n;i++) {
                        float sample=samples.get();
                        if(!Float.isFinite(sample)) throw new IOException("Non-finite Tiny-voca audio");
                        int x=Math.round(Math.max(-1f,Math.min(1f,sample))*32767f);
                        pcm[2*i]=(byte)x; pcm[2*i+1]=(byte)(x>>8);
                    }
                    if(!sink.write(pcm,2*n))break;
                }
            } catch (OrtException e) { if (!sink.stopped()) throw e; }
            finally { synchronized(running) { active=null; } }
        }
    }

    public void stop() {
        synchronized(running) { if(active!=null)try{active.setTerminate(true);}catch(OrtException ignored){} }
    }

    @Override public synchronized void close() throws OrtException {
        if (!closed) { closed=true;model.close(); }
    }
}
