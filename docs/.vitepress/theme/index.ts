import type { Theme } from 'vitepress'
import DefaultTheme from 'vitepress/theme'
import OfflineUuid from './components/OfflineUuid.vue'
import Home from './components/Home.vue'
import './custom.css'

export default {
  extends: DefaultTheme,
  enhanceApp({ app }) {
    app.component('OfflineUuid', OfflineUuid)
    app.component('Home', Home)
  }
} satisfies Theme
