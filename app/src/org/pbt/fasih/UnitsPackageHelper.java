/* Quantized unit decoder adapted from Fasih-Android v1.1; see upstream license. */
package org.pbt.fasih;
import java.io.*;
import java.util.Arrays;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
public final class UnitsPackageHelper {
    public static void unpackVqUnits(File src, File dst) throws IOException {
        {
            try (RandomAccessFile raf = new RandomAccessFile(src, "r");
                 FileChannel ch = raf.getChannel()) {
                long len = ch.size();
                if (len < 36 || len > 384L*1024*1024) {
                    throw new IOException("Truncated units.bin.q");
                }
                MappedByteBuffer buf = ch.map(FileChannel.MapMode.READ_ONLY, 0, len);
                buf.order(ByteOrder.LITTLE_ENDIAN);

                byte[] magic = new byte[8];
                buf.get(magic);
                if (!Arrays.equals(magic, "FSUQ0003".getBytes(StandardCharsets.US_ASCII))) {
                    throw new IOException("Invalid quantized unit table magic");
                }

                int nu = buf.getInt(8);
                int nutt = buf.getInt(12);
                int jd = buf.getInt(16);
                int nc = buf.getInt(20);
                if(nu<1||nu>12000000||nutt<0||nutt>100000||jd<1||jd>256||nc<0||nc>256)throw new IOException("Invalid unit table dimensions");
                int dStride = jd + 1;
                int rec = 16 + nc + 2 * dStride;
                int hl = 28 + 4 * jd + 20 * nutt + (nu + 7) / 8;

                if(hl+8L>len)throw new IOException("Truncated unit header");
                int p = hl;
                int mGroups = buf.getInt(p);
                int nrest = buf.getInt(p + 4);
                p += 8;
                if(mGroups<1||mGroups>256||nrest<0||nrest>12000000||hl+(long)nu*rec+(long)nrest*2*dStride>768L*1024*1024)throw new IOException("Invalid unit layout");

                int[] g0 = new int[mGroups];
                int[] gl = new int[mGroups];
                byte[][] books = new byte[mGroups][];
                for (int g = 0; g < mGroups; g++) {
                    if(p+8L>len)throw new IOException("Truncated codebook");
                    g0[g] = buf.getInt(p);
                    gl[g] = buf.getInt(p + 4);
                    p += 8;
                    if(gl[g]<1||gl[g]>dStride||g0[g]<0||g0[g]>dStride-gl[g])throw new IOException("Invalid codebook layout");
                    int w = 2 * gl[g];
                    if(p+256L*w>len)throw new IOException("Truncated codebook");
                    byte[] book = new byte[256 * w];
                    buf.position(p);
                    buf.get(book);
                    books[g] = book;
                    p += 256 * w;
                }

                int fixed = 16 + nc;
                int fixedStart = p;
                long codesStart = (long) fixedStart + (long) fixed * (long) nu;
                long ne = (long) nu + (long) nrest;

                if(codesStart+(long)mGroups*ne>len)throw new IOException("Truncated unit codes");
                File tmp = new File(dst.getParentFile(), dst.getName() + ".tmp");
                if (tmp.exists()) {
                    tmp.delete();
                }
                try (FileOutputStream fos = new FileOutputStream(tmp);
                     BufferedOutputStream bos = new BufferedOutputStream(fos, 1024 * 1024)) {
                    byte[] hdr = new byte[hl];
                    buf.position(0);
                    buf.get(hdr);
                    byte[] outMagic = "FSUV0003".getBytes(StandardCharsets.US_ASCII);
                    System.arraycopy(outMagic, 0, hdr, 0, 8);
                    bos.write(hdr);

                    final int batch = 4096;
                    byte[] outChunk = new byte[batch * rec];
                    for (int base = 0; base < nu; base += batch) {
                        int cnt = Math.min(batch, nu - base);
                        for (int j = 0; j < fixed; j++) {
                            int colPos = fixedStart + j * nu + base;
                            for (int i = 0; i < cnt; i++) {
                                outChunk[i * rec + j] = buf.get(colPos + i);
                            }
                        }
                        for (int g = 0; g < mGroups; g++) {
                            int w = 2 * gl[g];
                            byte[] book = books[g];
                            int featOff = fixed + 2 * g0[g];
                            long codeCol = codesStart + (long) g * ne + base;
                            for (int i = 0; i < cnt; i++) {
                                int code = buf.get((int) (codeCol + i)) & 0xFF;
                                System.arraycopy(book, code * w, outChunk, i * rec + featOff, w);
                            }
                        }
                        bos.write(outChunk, 0, cnt * rec);
                    }

                    if (nrest > 0) {
                        int edgeBytes = 2 * dStride;
                        byte[] restChunk = new byte[batch * edgeBytes];
                        for (int base = 0; base < nrest; base += batch) {
                            int cnt = Math.min(batch, nrest - base);
                            for (int g = 0; g < mGroups; g++) {
                                int w = 2 * gl[g];
                                byte[] book = books[g];
                                int featOff = 2 * g0[g];
                                long codeCol = codesStart + (long) g * ne + nu + base;
                                for (int i = 0; i < cnt; i++) {
                                    int code = buf.get((int) (codeCol + i)) & 0xFF;
                                    System.arraycopy(book, code * w, restChunk, i * edgeBytes + featOff, w);
                                }
                            }
                            bos.write(restChunk, 0, cnt * edgeBytes);
                        }
                    }
                    bos.flush();
                    fos.getFD().sync();
                }
                if (!tmp.renameTo(dst)) {
                    if (dst.exists()) {
                        dst.delete();
                    }
                    if (!tmp.renameTo(dst)) {
                        throw new IOException("Failed to rename unpacked units.bin");
                    }
                }
            }
        }
    }

}
