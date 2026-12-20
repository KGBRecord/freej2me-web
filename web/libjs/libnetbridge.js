// TCP for J2ME sockets: WebSocket <-> TCP proxy at /tcp?host=H&port=P (see proxy/ws-tcp-proxy.js)
const socks = new Map();
let nextId = 1;

function wake(s) {
    const w = s.waiter;
    s.waiter = null;
    if (w) w();
}

export default {
    async Java_pl_zb3_freej2me_bridge_net_TcpBridge_open(lib, host, port, tls) {
        const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
        const url = `${proto}//${location.host}/tcp?host=${encodeURIComponent(host)}&port=${port}${tls ? '&tls=1' : ''}`;
        return new Promise(resolve => {
            let ws;
            try { ws = new WebSocket(url); } catch (e) { resolve(-1); return; }
            ws.binaryType = 'arraybuffer';
            const s = { ws, chunks: [], off: 0, avail: 0, closed: false, waiter: null };
            ws.onopen = () => { const id = nextId++; socks.set(id, s); resolve(id); };
            ws.onmessage = e => { const c = new Uint8Array(e.data); s.chunks.push(c); s.avail += c.length; wake(s); };
            ws.onclose = ws.onerror = () => { s.closed = true; wake(s); resolve(-1); };
        });
    },
    async Java_pl_zb3_freej2me_bridge_net_TcpBridge_read(lib, id, buf, off, len) {
        const s = socks.get(id);
        if (!s) return -1;
        if (len === 0) return 0;
        while (s.avail === 0) {
            if (s.closed) return -1;
            await new Promise(r => { s.waiter = r; });
        }
        let n = 0;
        while (n < len && s.chunks.length) {
            const c = s.chunks[0];
            const take = Math.min(len - n, c.length - s.off);
            buf.set(c.subarray(s.off, s.off + take), off + n);
            n += take;
            s.off += take;
            if (s.off === c.length) { s.chunks.shift(); s.off = 0; }
        }
        s.avail -= n;
        return n;
    },
    async Java_pl_zb3_freej2me_bridge_net_TcpBridge_available(lib, id) {
        const s = socks.get(id);
        return s ? s.avail : 0;
    },
    async Java_pl_zb3_freej2me_bridge_net_TcpBridge_write(lib, id, buf, off, len) {
        const s = socks.get(id);
        if (!s || s.closed || s.ws.readyState !== 1) return -1;
        s.ws.send(buf.slice(off, off + len));
        return len;
    },
    async Java_pl_zb3_freej2me_bridge_net_TcpBridge_close(lib, id) {
        const s = socks.get(id);
        if (!s) return;
        socks.delete(id);
        s.closed = true;
        s.ws.close();
        wake(s);
    },
};
