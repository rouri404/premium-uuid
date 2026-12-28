<script setup lang="ts">
import { computed } from 'vue'
import { useData, withBase } from 'vitepress'

// All text comes from the `home` frontmatter of index.md and pt/index.md
const { frontmatter } = useData()
const t = computed(() => frontmatter.value.home)
const url = (link: string) => (link.startsWith('/') ? withBase(link) : link)
</script>

<template>
  <div class="home">
    <header class="hero">
      <h1><img :src="withBase('/wordmark.webp')" alt="PremiumUUID" width="1230" height="440" /></h1>
      <p class="tagline">{{ t.tagline }}</p>
      <p class="actions">
        <a v-for="(a, i) in t.actions" :key="a.link" :href="url(a.link)" :class="['action', { main: i === 0 }]">{{ a.text }}</a>
      </p>
    </header>

    <main class="body">
      <section class="compare" :aria-label="t.compare.title">
        <h2>{{ t.compare.title }}</h2>
        <dl>
          <div v-for="(row, i) in t.compare.rows" :key="row.uuid" :class="{ on: i === 1 }">
            <dt>{{ row.label }}</dt>
            <dd><code>{{ row.uuid }}</code><span>{{ row.note }}</span></dd>
          </div>
        </dl>
      </section>

      <aside class="notice">
        <strong>{{ t.notice.title }}</strong>
        <p>{{ t.notice.text }} <a :href="url(t.notice.link)">{{ t.notice.more }}</a></p>
      </aside>

      <section class="topics">
        <a v-for="f in t.topics" :key="f.title" :href="url(f.link)">
          <h2>{{ f.title }}</h2>
          <p>{{ f.text }}</p>
        </a>
      </section>
    </main>
  </div>
</template>

<style scoped>
.hero { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: min(620px, 78vh); padding: 56px 24px 64px; text-align: center; background: #a9d0ff url('/sky-day.webp') center / cover no-repeat; color: #0a1a3c; }
.dark .hero { background: #1b2a52 url('/sky-night.webp') center / cover no-repeat; color: #fff; }
.hero h1 { width: min(720px, 100%); margin: 0; }
.hero img { width: 100%; height: auto; filter: drop-shadow(0 10px 14px rgba(0, 10, 40, .35)); }
.tagline { max-width: 30em; margin: 28px 0 0; font-size: clamp(18px, 2.2vw, 22px); font-weight: 600; line-height: 1.4; text-wrap: balance; }
.actions { display: flex; flex-wrap: wrap; justify-content: center; gap: 12px; margin: 28px 0 0; }
.action { padding: 11px 22px; border: 2px solid #001a08; background: #f4f7f5; box-shadow: inset 0 -4px #b9c6be, inset 0 2px #fff; color: #10231a; font-weight: 600; line-height: 22px; }
.action.main { background: #17dd62; box-shadow: inset 0 -4px #009529, inset 0 2px #82f6ad; color: #001a08; }
.action:hover { filter: brightness(1.06); }
.action:active { box-shadow: inset 0 3px rgba(0, 0, 0, .25); }
.action:focus-visible { outline: 3px solid #fff; outline-offset: 2px; }

.body { max-width: 1000px; margin: 0 auto; padding: 56px 24px 88px; }
.compare h2 { margin: 0 0 16px; font-size: 24px; font-weight: 600; line-height: 1.3; }
.compare dl { margin: 0; border: 1px solid var(--vp-c-divider); }
.compare dl > div { display: grid; grid-template-columns: 200px 1fr; gap: 4px 24px; padding: 16px 20px; }
.compare dl > div + div { border-top: 1px solid var(--vp-c-divider); }
.compare dt { font-weight: 500; }
.compare dd { display: flex; flex-wrap: wrap; gap: 2px 14px; margin: 0; color: var(--vp-c-text-2); }
.compare code { font-family: var(--vp-font-family-mono); font-size: 15px; overflow-wrap: anywhere; }
.compare .on { background: var(--vp-c-brand-soft); }
.compare .on code { color: var(--vp-c-brand-1); font-weight: 600; }

.notice { margin: 24px 0 56px; padding: 16px 20px; background: var(--vp-c-danger-soft); line-height: 1.6; }
.notice p { margin: 4px 0 0; }
.notice a { color: var(--vp-c-text-1); font-weight: 500; text-decoration: underline; text-underline-offset: 3px; }

.topics { display: grid; grid-template-columns: repeat(auto-fit, minmax(270px, 1fr)); gap: 32px 40px; }
.topics a { display: block; padding-top: 14px; border-top: 2px solid var(--vp-c-divider); transition: border-color .15s; }
.topics a:hover, .topics a:focus-visible { border-color: var(--vp-c-brand-3); }
.topics h2 { margin: 0; font-size: 17px; font-weight: 600; line-height: 1.4; }
.topics a:hover h2 { color: var(--vp-c-brand-1); }
.topics p { margin: 6px 0 0; color: var(--vp-c-text-2); font-size: 15px; line-height: 1.6; }

@media (max-width: 640px) {
  .hero { min-height: 0; padding: 48px 20px 52px; }
  .body { padding-top: 40px; }
  .compare dl > div { grid-template-columns: 1fr; }
}
</style>
