package pl.zb3.freej2me.bridge.net;

/** TCP through a WebSocket->TCP proxy (see proxy/ws-tcp-proxy.js). Natives live in web/libjs/libnetbridge.js */
public class TcpBridge {
    /** returns socket id, or -1 on failure */
    public static native int open(String host, int port, boolean tls);
    /** blocks until data; returns bytes read, or -1 on EOF/closed */
    public static native int read(int id, byte[] buf, int off, int len);
    public static native int available(int id);
    public static native int write(int id, byte[] buf, int off, int len);
    public static native void close(int id);
}
