package javax.microedition.io;

import java.io.*;
import java.util.Vector;

/** minimal HTTP/1.0 client over SocketConnectionImpl (TLS done by the proxy), no redirects. */
public class HttpConnectionImpl implements HttpConnection {
	private final String url, host, file;
	private final boolean tls;
	private final int port;
	private String method = GET;
	private final Vector reqKeys = new Vector(), reqVals = new Vector();
	private final ByteArrayOutputStream body = new ByteArrayOutputStream();
	private SocketConnectionImpl sock;
	private InputStream in;
	private int code = -1;
	private String message;
	private final Vector hKeys = new Vector(), hVals = new Vector();

	public HttpConnectionImpl(String url) throws IOException {
		tls = url.startsWith("https://");
		if (!tls && !url.startsWith("http://")) throw new ConnectionNotFoundException(url);
		this.url = url;
		String rest = url.substring(tls ? 8 : 7);
		int slash = rest.indexOf('/');
		String hp = slash < 0 ? rest : rest.substring(0, slash);
		file = slash < 0 ? "/" : rest.substring(slash);
		int colon = hp.indexOf(':');
		host = colon < 0 ? hp : hp.substring(0, colon);
		port = colon < 0 ? (tls ? 443 : 80) : Integer.parseInt(hp.substring(colon + 1));
	}

	private void connect() throws IOException {
		if (in != null) return;
		sock = new SocketConnectionImpl(host, port, tls);
		OutputStream o = sock.openOutputStream();
		StringBuffer sb = new StringBuffer();
		sb.append(method).append(' ').append(file).append(" HTTP/1.0\r\nHost: ").append(host).append(port == (tls ? 443 : 80) ? "" : ":" + port).append("\r\n");
		boolean hasLen = false;
		for (int i = 0; i < reqKeys.size(); i++) {
			String k = (String) reqKeys.elementAt(i);
			if (k.equalsIgnoreCase("content-length")) hasLen = true;
			sb.append(k).append(": ").append(reqVals.elementAt(i)).append("\r\n");
		}
		if (!POST.equals(method) || body.size() == 0) hasLen = true;
		if (!hasLen) sb.append("Content-Length: ").append(body.size()).append("\r\n");
		sb.append("\r\n");
		o.write(sb.toString().getBytes("ISO-8859-1"));
		if (body.size() > 0) o.write(body.toByteArray());
		in = sock.openInputStream();
		String status = line(in);
		int sp = status.indexOf(' ');
		int sp2 = status.indexOf(' ', sp + 1);
		code = Integer.parseInt(status.substring(sp + 1, sp2 < 0 ? status.length() : sp2));
		message = sp2 < 0 ? "" : status.substring(sp2 + 1);
		String l;
		while ((l = line(in)).length() > 0) {
			int c = l.indexOf(':');
			if (c > 0) { hKeys.addElement(l.substring(0, c).trim()); hVals.addElement(l.substring(c + 1).trim()); }
		}
	}

	private static String line(InputStream s) throws IOException {
		StringBuffer sb = new StringBuffer();
		int c;
		while ((c = s.read()) != -1 && c != '\n') if (c != '\r') sb.append((char) c);
		if (c == -1 && sb.length() == 0) throw new EOFException();
		return sb.toString();
	}

	public void close() { if (sock != null) sock.close(); }
	public InputStream openInputStream() throws IOException { connect(); return in; }
	public DataInputStream openDataInputStream() throws IOException { return new DataInputStream(openInputStream()); }
	public OutputStream openOutputStream() { return body; }
	public DataOutputStream openDataOutputStream() { return new DataOutputStream(body); }

	public String getEncoding() { return null; }
	public long getLength() { return getHeaderFieldInt("content-length", -1); }
	public String getType() { return getHeaderField("content-type"); }
	public long getDate() { return 0; }
	public long getExpiration() { return 0; }
	public long getLastModified() { return 0; }
	public String getFile() { int q = file.indexOf('?'); return q < 0 ? file : file.substring(0, q); }
	public String getQuery() { int q = file.indexOf('?'); return q < 0 ? null : file.substring(q + 1); }
	public String getHost() { return host; }
	public int getPort() { return port; }
	public String getProtocol() { return tls ? "https" : "http"; }
	public String getRef() { return null; }
	public String getURL() { return url; }
	public String getRequestMethod() { return method; }
	public void setRequestMethod(String m) { method = m; }
	public String getRequestProperty(String k) {
		for (int i = 0; i < reqKeys.size(); i++) if (((String) reqKeys.elementAt(i)).equalsIgnoreCase(k)) return (String) reqVals.elementAt(i);
		return null;
	}
	public void setRequestProperty(String k, String v) { reqKeys.addElement(k); reqVals.addElement(v); }
	public int getResponseCode() throws IOException { connect(); return code; }
	public String getResponseMessage() throws IOException { connect(); return message; }
	public String getHeaderField(String name) {
		try { connect(); } catch (IOException e) { return null; }
		for (int i = 0; i < hKeys.size(); i++) if (((String) hKeys.elementAt(i)).equalsIgnoreCase(name)) return (String) hVals.elementAt(i);
		return null;
	}
	public String getHeaderField(int n) { try { connect(); } catch (IOException e) { return null; } return n < hVals.size() ? (String) hVals.elementAt(n) : null; }
	public String getHeaderFieldKey(int n) { try { connect(); } catch (IOException e) { return null; } return n < hKeys.size() ? (String) hKeys.elementAt(n) : null; }
	public long getHeaderFieldDate(String name, long def) { return def; }
	public int getHeaderFieldInt(String name, int def) {
		String v = getHeaderField(name);
		try { return v == null ? def : Integer.parseInt(v); } catch (NumberFormatException e) { return def; }
	}
}
