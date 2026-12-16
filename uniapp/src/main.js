import { createSSRApp } from 'vue'
import App from './App.vue'
import './styles/uni.css'

export function createApp() {
  const app = createSSRApp(App)
  return { app }
}
