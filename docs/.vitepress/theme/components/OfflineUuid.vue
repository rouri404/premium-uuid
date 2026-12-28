<script setup lang="ts">
import { computed, ref } from 'vue'

const props = defineProps<{ label: string; copy: string; copied: string; invalid: string }>()
const nick = ref('Notch')
const done = ref(false)

// MD5 of a short ASCII string (RFC 1321); Web Crypto does not offer MD5
function md5(text: string): number[] {
  const bytes = Array.from(new TextEncoder().encode(text))
  const bits = bytes.length * 8
  bytes.push(0x80)
  while (bytes.length % 64 !== 56) bytes.push(0)
  for (let i = 0; i < 8; i++) bytes.push(i < 4 ? (bits >>> (8 * i)) & 255 : 0)
  const shifts = [[7, 12, 17, 22], [5, 9, 14, 20], [4, 11, 16, 23], [6, 10, 15, 21]]
  const state = [0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476].map((x) => x | 0)
  for (let o = 0; o < bytes.length; o += 64) {
    const word = (i: number) =>
      bytes[o + i * 4] | (bytes[o + i * 4 + 1] << 8) | (bytes[o + i * 4 + 2] << 16) | (bytes[o + i * 4 + 3] << 24)
    let [a, b, c, d] = state
    for (let i = 0; i < 64; i++) {
      const round = i >> 4
      const f = [(b & c) | (~b & d), (d & b) | (~d & c), b ^ c ^ d, c ^ (b | ~d)][round]
      const g = [i, (5 * i + 1) % 16, (3 * i + 5) % 16, (7 * i) % 16][round]
      const sum = (a + f + word(g) + Math.floor(Math.abs(Math.sin(i + 1)) * 2 ** 32)) | 0
      const s = shifts[round][i % 4]
      a = d
      d = c
      c = b
      b = (b + ((sum << s) | (sum >>> (32 - s)))) | 0
    }
    ;[a, b, c, d].forEach((x, i) => (state[i] = (state[i] + x) | 0))
  }
  return state.flatMap((x) => [x & 255, (x >>> 8) & 255, (x >>> 16) & 255, (x >>> 24) & 255])
}

// Same as Java's UUID.nameUUIDFromBytes("OfflinePlayer:" + name)
const uuid = computed(() => {
  if (!/^\w{1,16}$/.test(nick.value)) return ''
  const h = md5('OfflinePlayer:' + nick.value)
  h[6] = (h[6] & 0x0f) | 0x30
  h[8] = (h[8] & 0x3f) | 0x80
  return h.map((x) => x.toString(16).padStart(2, '0')).join('').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5')
})

async function copyUuid() {
  await navigator.clipboard.writeText(uuid.value)
  done.value = true
  setTimeout(() => (done.value = false), 1500)
}
</script>

<template>
  <div class="offline-uuid">
    <label>
      {{ props.label }}
      <input v-model.trim="nick" maxlength="16" spellcheck="false" autocomplete="off" />
    </label>
    <output aria-live="polite">
      <code v-if="uuid">{{ uuid }}</code>
      <span v-else>{{ props.invalid }}</span>
    </output>
    <button type="button" :disabled="!uuid" @click="copyUuid">{{ done ? props.copied : props.copy }}</button>
  </div>
</template>

<style scoped>
.offline-uuid { display: flex; flex-wrap: wrap; align-items: end; gap: 12px 16px; margin: 16px 0; padding: 16px 20px; border-radius: 8px; background: var(--vp-c-bg-soft); }
label { display: grid; gap: 4px; font-size: 13px; font-weight: 500; color: var(--vp-c-text-2); }
input { width: 180px; height: 36px; padding: 0 10px; border: 1px solid var(--vp-c-border); border-radius: 6px; background: var(--vp-c-bg); color: var(--vp-c-text-1); font-size: 15px; }
input:focus-visible, button:focus-visible { outline: 2px solid var(--vp-c-brand-1); outline-offset: 1px; }
output { flex: 1 1 320px; display: flex; align-items: center; min-height: 36px; font-size: 14px; overflow-wrap: anywhere; }
button { height: 36px; padding: 0 14px; border-radius: 6px; background: var(--vp-c-brand-3); color: #fff; font-size: 14px; font-weight: 500; }
.dark button { background: #007b18; }
button:disabled { opacity: .5; cursor: not-allowed; }
</style>
