import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

function apiProxy() {
  return {
    target: 'http://localhost:8080',
    // A browser navigation asks for HTML. Serve the app so /customers and
    // /invoices/:id stay on the React routes. fetch() asks for JSON and is proxied.
    bypass(req) {
      const accept = req.headers.accept || ''
      if (accept.includes('text/html')) {
        return '/index.html'
      }
    }
  }
}

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/customers': apiProxy(),
      '/invoices': apiProxy(),
      '/billing-runs': apiProxy(),
      '/prices': apiProxy(),
      '/credit-rates': apiProxy()
    }
  }
})
