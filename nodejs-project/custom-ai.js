// One user-selected, OpenAI-compatible provider per local gateway/account.
const fs = require('fs')
const path = require('path')
const { randomUUID } = require('crypto')

function normalizeBase(value) {
  let u
  try { u = new URL(value) } catch (_) { throw Error('Enter a valid HTTPS base URL.') }
  const loopback = u.protocol === 'http:' && ['localhost', '127.0.0.1', '[::1]'].includes(u.hostname)
  if ((u.protocol !== 'https:' && !loopback) || u.username || u.password || u.search || u.hash)
    throw Error('Use an HTTPS base URL without credentials or query parameters.')
  u.pathname = u.pathname.replace(/\/+$/, '').replace(/\/(chat\/completions|models)$/, '') || '/v1'
  return u.toString().replace(/\/+$/, '')
}

function createCustomAI(dir, transport = (...args) => fetch(...args)) {
  const file = path.join(dir, 'custom-ai.json')
  let saved = { mode: 'default', base: '', key: '', models: [] }
  try {
    const stored = JSON.parse(fs.readFileSync(file, 'utf8'))
    if (!['default', 'custom'].includes(stored.mode) || typeof stored.key !== 'string' || !Array.isArray(stored.models))
      throw Error('Invalid saved provider')
    saved = stored
  } catch (err) {
    // Keep the gateway usable and prevent sending requests to a different provider after a corrupt save.
    if (err.code !== 'ENOENT') saved.mode = 'custom'
  }
  let tested = null
  function describe() {
    return { mode: saved.mode, base: saved.base, models: saved.models, configured: !!saved.key && !!saved.models.length }
  }
  function persist(next) {
    fs.mkdirSync(dir, { recursive: true })
    fs.writeFileSync(file + '.tmp', JSON.stringify(next), { mode: 0o600 })
    fs.renameSync(file + '.tmp', file)
    saved = next
    return describe()
  }
  async function discover(rawBase, rawKey) {
    const base = normalizeBase(rawBase)
    const key = String(rawKey || '').trim() || (base === saved.base ? saved.key : '')
    if (!key || /[\r\n]/.test(key)) throw Error('Enter an API key for this base URL.')
    const ids = new Set()
    let after = ''
    do {
      const url = new URL(base + '/models')
      if (after) url.searchParams.set('after', after)
      const res = await transport(url.toString(), { headers: { Authorization: 'Bearer ' + key },
        redirect: 'error', signal: AbortSignal.timeout(12000) })
      if (!res.ok) throw Error('Model discovery failed (HTTP ' + res.status + '). Check the URL and key.')
      const body = await res.json()
      if (!Array.isArray(body.data)) throw Error('The provider did not return an OpenAI-compatible model list.')
      const before = ids.size
      for (const item of body.data) if (typeof item?.id === 'string' && item.id.trim()) ids.add(item.id)
      if (!body.has_more) break
      if (before === ids.size || !body.last_id || body.last_id === after || ids.size >= 10000)
        throw Error('The provider returned an invalid or incomplete model list.')
      after = body.last_id
    } while (after)
    if (!ids.size) throw Error('No models are available for this key.')
    const token = randomUUID()
    tested = { base, key, ids, token, expires: Date.now() + 600000 }
    return { token, models: [...ids] }
  }
  function configure({ mode, token, models, remove }) {
    if (remove === true) { tested = null; return persist({ mode: 'default', base: '', key: '', models: [] }) }
    if (mode === 'default') return persist({ ...saved, mode })
    if (mode !== 'custom') throw Error('Select Default or Custom.')
    if (token) {
      if (tested?.token !== token || Date.now() >= tested.expires) throw Error('Tap Test again before adding models.')
      const selection = [...new Set(Array.isArray(models) ? models : [])]
      if (!selection.length || selection.some(m => !tested.ids.has(m))) throw Error('Select models from the tested list.')
      const next = persist({ mode, base: tested.base, key: tested.key, models: selection })
      tested = null
      return next
    }
    if (!describe().configured) throw Error('Test a provider and add at least one model.')
    return persist({ ...saved, mode })
  }
  // All attempts use a single saved profile. Neither redirects nor fallbacks may forward its key elsewhere.
  async function run(endpoint, makeBody, readResult) {
    const profile = saved
    if (profile.mode !== 'custom') throw Error('Custom provider is inactive.')
    const signal = AbortSignal.timeout(65000)
    let last = 'No compatible selected model.'
    for (const model of profile.models) {
      const body = makeBody(model)
      const headers = { Authorization: 'Bearer ' + profile.key }
      const form = body instanceof FormData
      if (!form) headers['Content-Type'] = 'application/json'
      const res = await transport(profile.base + endpoint, { method: 'POST', headers, redirect: 'error',
        signal, body: form ? body : JSON.stringify(body) })
      if (res.ok) {
        const result = await readResult(res)
        if (result) return result
        last = 'The AI service could not complete the request. Please try again.'
      } else {
        await res.body?.cancel()
        const err = Error(res.status === 429
          ? 'The AI service is busy right now. Please try again in a minute.'
          : 'The AI service could not complete the request. Please try again.')
        err.status = res.status
        if (res.status === 401) throw err
        last = err
      }
    }
    throw last instanceof Error ? last : Error(last)
  }
  function chat(messages) {
    return run('/chat/completions', model => ({ model, messages }), async res => {
      const content = (await res.json()).choices?.[0]?.message?.content
      return typeof content === 'string' ? content.trim() : null
    })
  }
  async function image(prompt, jpeg) {
    function imageBody(model) {
      if (!jpeg) return { model, prompt, n: 1 }
      const form = new FormData()
      form.append('model', model); form.append('prompt', prompt)
      form.append('image', new Blob([jpeg], { type: 'image/jpeg' }), 'edit.jpg')
      return form
    }
    async function imageBytes(url) {
      if (!url) return null
      if (/^data:image\/[\w.+-]+;base64,/i.test(url)) return Buffer.from(url.slice(url.indexOf(',') + 1), 'base64')
      if (new URL(url).protocol !== 'https:') return null
      // A signed asset URL has its own authorization. Do not pass provider credentials.
      const asset = await transport(url, { redirect: 'error', signal: AbortSignal.timeout(15000) })
      if (asset.ok && /^image\//.test(asset.headers.get('content-type') || '')) return Buffer.from(await asset.arrayBuffer())
      return null
    }
    const profile = saved
    try {
      return await run(jpeg ? '/images/edits' : '/images/generations', imageBody, async res => {
        const data = (await res.json()).data?.[0]
        return data?.b64_json ? Buffer.from(data.b64_json, 'base64') : imageBytes(data?.url)
      })
    } catch (err) {
      if (saved !== profile || ![400, 404, 405, 422, 501].includes(err.status)) throw err
      // Some compatible providers expose image output only through multimodal chat.
      const parts = [{ type: 'text', text: prompt }]
      if (jpeg) parts.push({ type: 'image_url', image_url: { url: 'data:image/jpeg;base64,' + jpeg.toString('base64') } })
      return run('/chat/completions', model => ({ model, modalities: ['image', 'text'], messages: [{ role: 'user', content: parts }] }), async res => {
        const msg = (await res.json()).choices?.[0]?.message
        const part = Array.isArray(msg?.content) ? msg.content.find(p => p?.image_url?.url) : null
        return imageBytes(msg?.images?.[0]?.image_url?.url || part?.image_url?.url)
      })
    }
  }
  return { describe, discover, configure, run, chat, image, get active() { return saved.mode === 'custom' } }
}
module.exports = { createCustomAI, normalizeBase }
