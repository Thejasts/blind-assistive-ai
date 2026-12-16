const http = require('http');
const https = require('https');
const fs = require('fs');
const path = require('path');

const WEB_DIR = path.resolve(__dirname);
const HTTP_PORT = 8080;
const HTTPS_PORT = 8443;
const PFX_PATH = path.join(WEB_DIR, 'cert.pfx');
const PFX_PASS = 'tevish';

const MIME_TYPES = {
    '.html': 'text/html; charset=utf-8',
    '.css': 'text/css; charset=utf-8',
    '.js': 'application/javascript; charset=utf-8',
    '.json': 'application/json; charset=utf-8',
    '.svg': 'image/svg+xml',
    '.png': 'image/png',
    '.jpg': 'image/jpeg',
    '.jpeg': 'image/jpeg',
    '.ico': 'image/x-icon',
    '.apk': 'application/vnd.android.package-archive',
    '.wav': 'audio/wav',
    '.mp3': 'audio/mpeg',
    '.bin': 'application/octet-stream',
    '.tflite': 'application/octet-stream'
};

function handleRequest(req, res) {
    let reqPath = req.url.split('?')[0];
    if (reqPath === '/' || reqPath === '') {
        reqPath = '/index.html';
    }

    const safePath = path.normalize(reqPath).replace(/^(\.\.[\/\\])+/, '');
    const filePath = path.join(WEB_DIR, safePath);

    fs.stat(filePath, (err, stats) => {
        if (err || !stats.isFile()) {
            res.writeHead(404, { 'Content-Type': 'text/plain' });
            res.end('404 Not Found');
            return;
        }

        const ext = path.extname(filePath).toLowerCase();
        const contentType = MIME_TYPES[ext] || 'application/octet-stream';

        const headers = {
            'Content-Type': contentType,
            'Content-Length': stats.size,
            'Access-Control-Allow-Origin': '*'
        };

        if (ext === '.apk') {
            headers['Content-Disposition'] = 'attachment; filename="tevish.apk"';
        }

        res.writeHead(200, headers);
        fs.createReadStream(filePath).pipe(res);
    });
}

// 1. Start HTTP Server
const httpServer = http.createServer(handleRequest);
httpServer.listen(HTTP_PORT, '0.0.0.0', () => {
    console.log(`[HTTP]  Server running at http://0.0.0.0:${HTTP_PORT}`);
});

// 2. Start HTTPS Server (if cert exists)
if (fs.existsSync(PFX_PATH)) {
    try {
        const httpsOptions = {
            pfx: fs.readFileSync(PFX_PATH),
            passphrase: PFX_PASS
        };
        const httpsServer = https.createServer(httpsOptions, handleRequest);
        httpsServer.listen(HTTPS_PORT, '0.0.0.0', () => {
            console.log(`[HTTPS] Secure Camera Server running at https://0.0.0.0:${HTTPS_PORT}`);
        });
    } catch (e) {
        console.error('Failed to start HTTPS server:', e.message);
    }
} else {
    console.warn('[HTTPS] cert.pfx not found. Mobile camera requires HTTPS.');
}
