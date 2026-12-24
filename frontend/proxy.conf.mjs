// Dev-server proxy for `ng serve`: forwards /api to the backend.
// Default http://localhost:8080; override when the backend runs elsewhere, e.g. the
// Docker backend published on another port:  API_PROXY_TARGET=http://localhost:18080 npm start
const target = process.env.API_PROXY_TARGET ?? 'http://localhost:8080';

export default {
  '/api': { target, secure: false, changeOrigin: true },
};
