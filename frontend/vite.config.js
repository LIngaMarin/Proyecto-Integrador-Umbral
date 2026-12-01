import { defineConfig } from 'vite';

const proxy = {
  '/api': {
    target: process.env.UMBRAL_API_TARGET || 'http://127.0.0.1:8080',
    changeOrigin: true,
    configure(proxyServer) {
      proxyServer.on('error', (_error, _request, response) => {
        if (!response?.writeHead || response.headersSent || response.writableEnded) return;
        response.writeHead(503, { 'Content-Type': 'application/json; charset=utf-8' });
        response.end(JSON.stringify({ code: 'CAMPUS_API_UNREACHABLE' }));
      });
    },
  },
};

export default defineConfig({
  server: { port: 5175, strictPort: true, proxy },
  preview: { proxy },
});
