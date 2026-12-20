// WebSocket -> TCP proxy for freej2me-web. Usage: ALLOW=host:port,host2:* node ws-tcp-proxy.js [listen-port]
// Only targets in ALLOW are reachable (this is an open relay otherwise). localhost/127.0.0.1 map to host.docker.internal.
const http = require('http');
const net = require('net');
const tlsMod = require('tls');
const { WebSocketServer } = require('ws');

const allow = (process.env.ALLOW || '').split(',').map(s => s.trim()).filter(Boolean);
const ok = (h, p) => allow.some(a => { const [ah, ap] = a.split(':'); return ah === h && (ap === '*' || ap === String(p)); });
const mapHost = h => (h === 'localhost' || h === '127.0.0.1') ? (process.env.LOCAL_HOST || 'host.docker.internal') : h;

const wss = new WebSocketServer({ noServer: true });
const server = http.createServer((_, res) => { res.writeHead(404); res.end(); });

server.on('upgrade', (req, socket, head) => {
    const u = new URL(req.url, 'http://x');
    const host = u.searchParams.get('host'), port = Number(u.searchParams.get('port'));
    if (u.pathname !== '/tcp' || !host || !(port > 0 && port < 65536) || !ok(host, port)) {
        socket.end('HTTP/1.1 403 Forbidden\r\n\r\n');
        return;
    }
    const secure = u.searchParams.get('tls') === '1';
    const tcp = secure ? tlsMod.connect({ host, port, servername: host }) : net.connect(port, mapHost(host));
    tcp.once('error', () => socket.end('HTTP/1.1 502 Bad Gateway\r\n\r\n'));
    tcp.once(secure ? 'secureConnect' : 'connect', () => {
        tcp.removeAllListeners('error');
        wss.handleUpgrade(req, socket, head, ws => {
            tcp.setNoDelay(true);
            tcp.on('data', d => ws.send(d));
            tcp.on('close', () => ws.close());
            tcp.on('error', () => ws.terminate());
            ws.on('message', d => tcp.write(d));
            ws.on('close', () => tcp.destroy());
            ws.on('error', () => tcp.destroy());
        });
    });
});

server.listen(Number(process.argv[2]) || 8090, () => console.log('ws-tcp-proxy up, allow=' + (allow.join(',') || '(none)')));
