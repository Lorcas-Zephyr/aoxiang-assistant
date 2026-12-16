import { defineConfig } from 'vite'
import uniModule from '@dcloudio/vite-plugin-uni'

// The published CLI is CommonJS; support both its CJS wrapper and direct default export.
const uni = uniModule.default || uniModule

export default defineConfig({
  plugins: [uni()],
})
