package javax.microedition.io;

import java.io.*;
import pl.zb3.freej2me.bridge.net.TcpBridge;

public class SocketConnectionImpl implements SocketConnection {
	private final String host;
	private final int port;
	private int id;
	private boolean closed;

	public SocketConnectionImpl(String host, int port) throws IOException {
		this(host, port, false);
	}

	public SocketConnectionImpl(String host, int port, boolean tls) throws IOException {
		this.host = host;
		this.port = port;
		id = TcpBridge.open(host, port, tls);
		if (id < 0) throw new ConnectionNotFoundException("cannot connect " + host + ":" + port);
	}

	private final InputStream in = new InputStream() {
		// one native call (async, slow in CheerpJ) per chunk instead of per byte
		private final byte[] buf = new byte[16384];
		private int pos, lim;
		private boolean fill() throws IOException {
			if (closed) throw new IOException("closed");
			int n = TcpBridge.read(id, buf, 0, buf.length);
			if (n < 0) return false;
			pos = 0;
			lim = n;
			return true;
		}
		public synchronized int read() throws IOException {
			if (pos == lim && !fill()) return -1;
			return buf[pos++] & 0xff;
		}
		public synchronized int read(byte[] b, int off, int len) throws IOException {
			if (len == 0) return 0;
			if (pos == lim && !fill()) return -1;
			int n = Math.min(len, lim - pos);
			System.arraycopy(buf, pos, b, off, n);
			pos += n;
			return n;
		}
		public synchronized int available() { return closed ? 0 : (lim - pos) + TcpBridge.available(id); }
		public void close() { SocketConnectionImpl.this.close(); }
	};

	private final OutputStream out = new OutputStream() {
		public void write(int v) throws IOException { write(new byte[] {(byte) v}, 0, 1); }
		public void write(byte[] b, int off, int len) throws IOException {
			if (closed || TcpBridge.write(id, b, off, len) < 0) throw new IOException("closed");
		}
		public void close() { SocketConnectionImpl.this.close(); }
	};

	public synchronized void close() {
		if (!closed) { closed = true; TcpBridge.close(id); }
	}

	public InputStream openInputStream() { return in; }
	public DataInputStream openDataInputStream() { return new DataInputStream(in); }
	public OutputStream openOutputStream() { return out; }
	public DataOutputStream openDataOutputStream() { return new DataOutputStream(out); }

	public String getAddress() { return host; }
	public String getLocalAddress() { return "127.0.0.1"; }
	public int getLocalPort() { return 0; }
	public int getPort() { return port; }
	public int getSocketOption(byte option) { return 0; }
	public void setSocketOption(byte option, int value) {}
}
