import { defineConfig } from 'vite'
import path from 'path'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [
    // The React and Tailwind plugins are both required for Make, even if
    // Tailwind is not being actively used – do not remove them
    react(),
    tailwindcss(),
  ],
  resolve: {
    alias: {
      // Alias @ to the src directory
      '@': path.resolve(__dirname, './src'),
    },
  },

  // 빌드 결과를 Spring Boot 정적 리소스 폴더로 내보냄 (localhost:8080에서 화면 제공).
  // 이 폴더는 빌드할 때마다 비워지므로 직접 파일을 넣지 말 것. 정적 파일은 frontend/public에 둔다.
  build: {
    outDir: path.resolve(__dirname, '../src/main/resources/static'),
    emptyOutDir: true,
  },

  // 개발 서버(npm run dev)에서 /api 요청을 Spring Boot로 전달
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },

  // File types to support raw imports. Never add .css, .tsx, or .ts files to this.
  assetsInclude: ['**/*.svg', '**/*.csv'],
})
