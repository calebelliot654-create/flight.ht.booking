import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const repoName = process.env.GITHUB_REPOSITORY?.split('/')[1] || '';
const isUserOrOrgSite = repoName.endsWith('.github.io');
const base = process.env.GITHUB_ACTIONS === 'true' && repoName && !isUserOrOrgSite
  ? `/${repoName}/`
  : '/';

export default defineConfig({
  plugins: [react()],
  base,
  server: {
    host: '0.0.0.0',
    proxy: {
      '/api': {
        target: process.env.API_PROXY_TARGET || 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
});
