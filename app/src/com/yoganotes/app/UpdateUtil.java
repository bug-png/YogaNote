package com.yoganotes.app;
import java.io.*;
import java.security.MessageDigest;

/** Pure-Java helpers for the in-app updater (no Android deps, JVM-testable).
 *  The update source is a public GitHub repo; the APK is stored there as
 *  wrapped base64 text (YogaNotes.apk.b64) because only text files can be
 *  pushed through the available tooling. The app downloads that text,
 *  stream-decodes it back to the APK, verifies SHA-256, then installs. */
public final class UpdateUtil {
    private UpdateUtil(){}

    private static int val(int c){
        if(c>='A'&&c<='Z') return c-'A';
        if(c>='a'&&c<='z') return c-'a'+26;
        if(c>='0'&&c<='9') return c-'0'+52;
        if(c=='+') return 62;
        if(c=='/') return 63;
        return -1;
    }

    public interface Progress { void onProgress(long read, long total); }

    /** Stream-decode base64 text (whitespace ignored) to out. Returns bytes written.
     *  Throws IOException on invalid characters / truncated padding. */
    public static long decodeBase64Stream(InputStream in, OutputStream out, long total, Progress prog) throws IOException {
        byte[] buf=new byte[65536]; byte[] ob=new byte[49152]; int oi=0;
        int[] quad=new int[4]; int q=0; boolean pad=false; long written=0, read=0; int r;
        while((r=in.read(buf))>0){
            read+=r;
            for(int i=0;i<r;i++){
                int c=buf[i]&0xFF;
                if(c==' '||c=='\n'||c=='\r'||c=='\t') continue;
                if(c=='='){ pad=true; quad[q++]=-2; }
                else {
                    if(pad) throw new IOException("base64 data after padding");
                    int v=val(c);
                    if(v<0) throw new IOException("invalid base64 character: "+(char)c);
                    quad[q++]=v;
                }
                if(q==4){
                    int pads=(quad[3]==-2?1:0)+(quad[2]==-2?1:0);
                    if(quad[0]==-2||quad[1]==-2) throw new IOException("invalid base64 padding");
                    int n=(quad[0]<<18)|(quad[1]<<12)|((pads==2?0:quad[2])<<6)|(pads>=1?0:quad[3]);
                    ob[oi++]=(byte)(n>>16);
                    if(pads<2) ob[oi++]=(byte)(n>>8);
                    if(pads<1) ob[oi++]=(byte)n;
                    q=0;
                    if(oi>ob.length-4){ out.write(ob,0,oi); written+=oi; oi=0; }
                }
            }
            if(prog!=null) prog.onProgress(read,total);
        }
        if(q!=0) throw new IOException("truncated base64 (leftover "+q+" chars)");
        if(oi>0){ out.write(ob,0,oi); written+=oi; }
        out.flush();
        return written;
    }

    public static String sha256Hex(File f) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        InputStream in=new FileInputStream(f); byte[] buf=new byte[65536]; int r;
        while((r=in.read(buf))>0) md.update(buf,0,r);
        in.close();
        StringBuilder sb=new StringBuilder();
        for(byte b:md.digest()) sb.append(String.format("%02x",b&0xFF));
        return sb.toString();
    }

    /** True if expected is empty (nothing to verify) or matches the file. */
    public static boolean verifySha256(File f, String expected) throws Exception {
        if(expected==null||expected.trim().length()==0) return true;
        return sha256Hex(f).equalsIgnoreCase(expected.trim());
    }
}
