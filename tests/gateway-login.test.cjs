// Run after installing nodejs-project's dependencies: node --test tests/gateway-login.test.cjs
const { test } = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const vm = require('node:vm')
const { EventEmitter } = require('node:events')
const { createRequire } = require('node:module')

const entry = path.resolve(__dirname, '../nodejs-project/main.js')
const fromGateway = createRequire(entry)
const baileys = fromGateway('@whiskeysockets/baileys')
const source = fs.readFileSync(entry, 'utf8')

async function boot(dir, aiTransport, fetchMock) {
  let bootGateway
  let now = Date.now()
  const routes = new Map()
  const sockets = []
  const timeouts = new Set()
  const intervals = new Map()
  const app = {
    use() {},
    get(route, handler) { routes.set(route, handler) },
    post(route, handler) { routes.set(route, handler) },
    listen(port, host, fn) { bootGateway = fn; return {} },
  }
  const express = Object.assign(() => app, { json: () => () => {} })
  const authDir = path.join(dir, 'auth')
  fs.writeFileSync(path.join(dir, 'wa_version.json'), JSON.stringify({ version: [2, 3000, 1056554060], at: now }))
  function socket({ auth }) {
    const ev = new EventEmitter()
    const ws = Object.assign(new EventEmitter(), { isOpen: true })
    const sock = {
      ev, ws, auth, logoutCalls: 0, queryCalls: 0,
      async query() { this.queryCalls++ },
      async sendPresenceUpdate() {},
      async end() { ws.isOpen = false },
      async logout() { this.logoutCalls++ },
      async requestPairingCode(number) {
        const code = 'TESTCODE'
        ev.emit('creds.update', { pairingCode: code, me: { id: number + '@s.whatsapp.net' } })
        return code
      },
    }
    sockets.push(sock)
    return sock
  }
  const ctx = vm.createContext({
    require(name) {
      if (name === './custom-ai' && aiTransport) {
        return { createCustomAI: dir => fromGateway(name).createCustomAI(dir, aiTransport) }
      }
      if (name === '@whiskeysockets/baileys') return { ...baileys, default: socket }
      if (name === 'express') return express
      if (name === 'https') return { get() { throw Error('network disabled in test') } }
      return fromGateway(name)
    },
    process: { env: { WAGW_AUTH_DIR: authDir, WAGW_DATA_DIR: dir }, on() {} },
    console: { log() {}, warn() {}, error() {} }, Buffer, fetch: fetchMock, AbortController,
    Date: class extends Date { static now() { return now } },
    setTimeout(fn, ms) {
      const timer = { fn, ms, unref() {} }
      timeouts.add(timer)
      return timer
    },
    clearTimeout(timer) { timeouts.delete(timer) },
    setInterval(fn, ms) { intervals.set(ms, fn); return { unref() {} } },
    clearInterval() {},
  })
  vm.runInContext(source, ctx, { filename: entry })
  await bootGateway()
  await new Promise(resolve => setImmediate(resolve))
  assert.equal(sockets.length, 1)
  async function request(route, body = {}) {
    let result
    const res = { status() { return res }, json(value) { result = value } }
    await routes.get(route)({ body }, res)
    return result
  }
  return {
    sockets, request,
    async runTimers(ms) {
      for (const timer of [...timeouts].filter(t => t.ms === ms)) {
        timeouts.delete(timer)
        await timer.fn()
      }
    },
    async tickWatchdog(ms) { now += ms; intervals.get(10000)(); await new Promise(resolve => setImmediate(resolve)) },
    async reconnectAfterClose(code) {
      const before = sockets.length
      const pending = new Set(timeouts)
      sockets.at(-1).ev.emit('connection.update', { connection: 'close', lastDisconnect: { error: { output: { statusCode: code } } } })
      const timer = [...timeouts].find(t => !pending.has(t))
      assert.ok(timer, 'disconnect should schedule a reconnect')
      timeouts.delete(timer)
      timer.fn()
      await new Promise(resolve => setImmediate(resolve))
      assert.equal(sockets.length, before + 1)
    },
  }
}

function tempDir(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'ayx-login-test-'))
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }))
  return dir
}

test('QR survives resume and watchdog, pairing survives 515, offline reconnects and cold boot', async t => {
  const dir = tempDir(t)
  const app = await boot(dir)
  const first = app.sockets[0]
  first.ev.emit('connection.update', { connection: 'connecting', qr: 'test-qr' })
  await app.tickWatchdog(65000)
  await app.request('/ensure-live')
  assert.equal(app.sockets.length, 1)
  assert.equal((await app.request('/status')).hasQr, true)

  first.ev.emit('creds.update', { me: { id: 'test@s.whatsapp.net' }, account: { details: Buffer.from('test') } })
  const paired = await app.request('/status')
  assert.equal(paired.registered, true)
  assert.equal(paired.hasQr, false)
  assert.equal((await app.request('/reconnect', { refreshQrOnly: true })).ok, false)
  assert.equal((await app.request('/logout', { onlyIfExpired: true })).ok, false)
  assert.equal(first.logoutCalls, 0)
  await app.reconnectAfterClose(baileys.DisconnectReason.restartRequired)
  assert.equal(app.sockets[1].auth.creds.me.id, 'test@s.whatsapp.net')
  app.sockets[1].ev.emit('connection.update', { connection: 'open' })
  await app.tickWatchdog(65000)
  assert.equal(app.sockets.length, 2, 'Baileys exposes ws.isOpen')
  for (const code of [503, 408, 428, 408, 428, 408, 428, 408, 428]) await app.reconnectAfterClose(code)
  assert.equal(app.sockets.at(-1).auth.creds.me.id, 'test@s.whatsapp.net')
  assert.equal((await app.request('/status')).needRelogin, false)

  for (const recoverBackup of [false, true]) {
    if (recoverBackup) fs.writeFileSync(path.join(dir, 'auth', 'creds.json'), '{')
    const resumed = await boot(dir)
    assert.equal((await resumed.request('/status')).registered, true)
    assert.deepEqual(Buffer.from(resumed.sockets[0].auth.creds.account.details), Buffer.from('test'))
    assert.equal((await resumed.request('/status')).hasQr, false)
  }
})

test('interrupted phone pairing remains unlinked; only an explicit reset removes a revoked login', async t => {
  const dir = tempDir(t)
  let app = await boot(dir)
  app.sockets[0].ev.emit('connection.update', { qr: 'test-qr' })
  assert.equal((await app.request('/pair', { number: '1234567890' })).code, 'TESTCODE')
  assert.equal((await app.request('/status')).registered, false)
  app = await boot(dir)
  const active = app.sockets[0]
  assert.equal(active.auth.creds.me, undefined)
  active.ev.emit('creds.update', { me: { id: 'test@s.whatsapp.net' }, account: {} })
  active.ev.emit('connection.update', { connection: 'close', lastDisconnect: { error: { output: { statusCode: 401 } } } })
  assert.equal((await app.request('/status')).needRelogin, true)
  assert.ok(fs.existsSync(path.join(dir, 'auth', 'creds.json')))
  assert.equal((await app.request('/logout', { onlyIfExpired: true })).ok, true)
  active.ev.emit('creds.update', { me: { id: 'stale@s.whatsapp.net' } })
  assert.equal((await app.request('/status')).needRelogin, false)
  assert.equal((await app.request('/status')).registered, false)
  assert.equal(fs.existsSync(path.join(dir, 'auth', 'creds.json.bak')), false)
  assert.equal((await (await boot(dir)).request('/status')).registered, false)
})

test('refreshing a QR starts a fresh handshake without logging out or deleting session files', async t => {
  const dir = tempDir(t)
  const app = await boot(dir)
  const first = app.sockets[0]
  first.ev.emit('connection.update', { connection: 'connecting', qr: 'first-qr' })
  const marker = path.join(dir, 'auth', 'test-marker')
  fs.writeFileSync(marker, 'keep')
  assert.equal((await app.request('/reconnect', { refreshQrOnly: true })).ok, true)
  assert.equal(first.logoutCalls, 0)
  assert.equal(fs.readFileSync(marker, 'utf8'), 'keep')
  first.ev.emit('connection.update', { connection: 'close', lastDisconnect: { error: { output: { statusCode: 401 } } } })
  const fresh = app.sockets.at(-1)
  fresh.ev.emit('connection.update', { qr: 'second-qr' })
  assert.equal((await app.request('/status')).hasQr, true)
  assert.equal((await app.request('/status')).needRelogin, false)
})

test('sparse paired history requests conversations without a first message or scroll', async t => {
  const app = await boot(tempDir(t))
  const sock = app.sockets[0]
  const requests = []
  sock.sendPeerDataOperationMessage = async request => { requests.push(request) }
  sock.ev.emit('creds.update', { me: { id: 'test@s.whatsapp.net' }, account: {} })
  sock.ev.emit('connection.update', { connection: 'open' })
  sock.ev.emit('messaging-history.set', { syncType: 6, progress: 100, messages: [] })
  await app.runTimers(15000)
  assert.equal(requests.length, 1)
  assert.equal(requests[0].peerDataOperationRequestType, baileys.proto.Message.PeerDataOperationRequestType.RECENT_CONVERSATIONS_ON_DEMAND_REQUEST)
  const jids = ['15550001000@s.whatsapp.net', '15550002000@s.whatsapp.net']
  const syncType = baileys.proto.HistorySync.HistorySyncType.RECENT_CONVERSATIONS_ON_DEMAND
  assert.ok(baileys.PROCESSABLE_HISTORY_TYPES.includes(syncType))
  const payload = baileys.processHistoryMessage({ syncType, conversations: jids.map((id, index) => ({
    id, messages: [{ message: { key: { id: 'history-' + index, fromMe: false }, messageTimestamp: 123, message: { conversation: 'Hello' } } }],
  })) })
  sock.ev.emit('messaging-history.set', payload)
  assert.deepEqual(Array.from((await app.request('/chats')).items, c => c.jid).sort(), jids)
  assert.ok((await app.request('/status')).historyRev > 0)
  await app.runTimers(90000)
  assert.equal(requests.length, 1)
})

test('verified business names repair cached phone labels and follow the sender across WhatsApp IDs', async t => {
  const dir = tempDir(t)
  const pn = '15550001000@s.whatsapp.net'
  const lid = '73000000001@lid'
  const unrelated = '15550002000@s.whatsapp.net'
  fs.writeFileSync(path.join(dir, 'chats.json'), JSON.stringify([
    { jid: pn, name: '+1 (555) 000-1000' },
    { jid: unrelated, name: '' },
  ]))
  const app = await boot(dir)
  const ev = app.sockets[0].ev
  const name = async jid => (await app.request('/chats')).items.find(c => c.jid === jid).name
  ev.emit('messaging-history.set', { messages: [{
    key: { remoteJid: lid, remoteJidAlt: pn, fromMe: false, id: 'biz-in' },
    pushName: '+1 (555) 000-1000', verifiedBizName: 'Example Shop',
    message: { conversation: 'Order confirmed' }, messageTimestamp: 100,
  }] })
  assert.equal(await name(pn), 'Example Shop')
  ev.emit('contacts.update', [{ id: lid, notify: 'Order updates' }])
  assert.equal(await name(pn), 'Example Shop')
  assert.equal((await app.request('/contacts')).items.find(c => c.jid === pn).name, 'Example Shop')
  ev.emit('contacts.update', [{ id: pn, name: 'My shop contact' }])
  assert.equal(await name(pn), 'My shop contact')
  ev.emit('messaging-history.set', { messages: [{
    key: { remoteJid: unrelated, fromMe: true, id: 'biz-out' },
    pushName: 'My own name', verifiedBizName: 'My own company',
    message: { conversation: 'Hello' }, messageTimestamp: 101,
  }] })
  assert.equal(await name(unrelated), '')
})

test('custom model discovery, selection and fallback apply to text, vision, lyrics and image edits', async t => {
  const dir = tempDir(t)
  const calls = []
  const api = 'https://provider.example/v1'
  async function transport(url, opts) {
    assert.ok(url.startsWith(api + '/'))
    assert.equal(opts.headers.Authorization, 'Bearer fixture-key')
    assert.equal(opts.redirect, 'error')
    calls.push(url)
    if (url.endsWith('/models')) return Response.json({ data: [{ id: 'unavailable' }], has_more: true, last_id: 'unavailable' })
    if (url.endsWith('/models?after=unavailable')) return Response.json({ data: [{ id: 'working' }, { id: 'ignored' }] })
    const model = opts.body instanceof FormData ? opts.body.get('model') : JSON.parse(opts.body).model
    if (model === 'unavailable') return Response.json({}, { status: 404 })
    assert.equal(model, 'working')
    if (url.endsWith('/images/edits')) return Response.json({ data: [{ b64_json: Buffer.from('edited').toString('base64') }] })
    assert.ok(url.endsWith('/chat/completions'))
    const msg = JSON.parse(opts.body).messages.at(-1)
    const content = Array.isArray(msg.content) ? 'red circle' : msg.content.startsWith('1|') ? '1| new line' : 'translated'
    return Response.json({ choices: [{ message: { content } }] })
  }
  const app = await boot(dir, transport)
  assert.equal((await app.request('/settings')).customAi.mode, 'default')
  const result = await app.request('/ai/models', { base: api + '/chat/completions', key: 'fixture-key' })
  assert.deepEqual([...result.models], ['unavailable', 'working', 'ignored'])
  const save = models => app.request('/settings', { customAi: { mode: 'custom', token: result.token, models } })
  assert.ok((await save(['invented'])).error)
  assert.equal((await app.request('/settings')).customAi.mode, 'default')
  const stored = await save(['unavailable', 'working'])
  assert.equal(stored.customAi.mode, 'custom')
  assert.equal(JSON.stringify(stored).includes('fixture-key'), false)
  const restarted = await boot(dir, transport)
  assert.equal((await restarted.request('/translate', { text: 'hello' })).text, 'translated')
  assert.equal((await restarted.request('/visiontest')).text, 'red circle')
  assert.deepEqual([...(await restarted.request('/translatelines', {
    lines: ['old line'], api: { url: 'https://old.example/', key: 'old', model: 'ignored' },
  })).lines], ['new line'])
  assert.equal((await restarted.request('/ai/custom/edit', { prompt: 'edit', jpeg: 'YQ==' })).image, 'ZWRpdGVk')
  assert.equal(calls.filter(u => u.endsWith('/chat/completions')).length, 6)
  assert.ok((await restarted.request('/ai/models', { base: 'https://other.example/v1', key: '' })).error)
  await restarted.request('/settings', { customAi: { mode: 'default' } })
  assert.equal((await restarted.request('/translate', { text: 'hello' })).ok, false)
  assert.equal((await restarted.request('/settings', { customAi: { mode: 'custom' } })).customAi.configured, true)
  await restarted.request('/settings', { customAi: { remove: true } })
  assert.equal((await restarted.request('/settings')).customAi.configured, false)
})

test('lyrics translate: custom 429 + refusal provider ke baad agla provider, sab fail par saaf error', async t => {
  const dir = tempDir(t)
  const api = 'https://provider.example/v1'
  async function transport(url, opts) {
    if (url.endsWith('/models')) return Response.json({ data: [{ id: 'busy' }] })
    return Response.json({}, { status: 429 })
  }
  const lyricCalls = []
  async function fetchMock(url, opts) {
    const key = String(opts.headers.Authorization || '')
    lyricCalls.push(key.replace('Bearer ','').length + ':' + key.slice(-4))
    if (key.includes('refusal-key')) return Response.json({ choices: [{ message: { content: 'I cannot translate or reproduce the full lyrics of copyrighted songs. It is a popular song composed by someone.' } }] })
    if (key.includes('busy-key')) return Response.json({}, { status: 429 })
    return Response.json({ choices: [{ message: { content: '1| first translated\n2| second translated' } }] })
  }
  const app = await boot(dir, transport, fetchMock)
  const result = await app.request('/ai/models', { base: api, key: 'fixture-key' })
  await app.request('/settings', { customAi: { mode: 'custom', token: result.token, models: ['busy'] } })
  await app.request('/settings', { aiLyricsApis: [
    { name: 'Refusal', url: 'https://lyric.example/chat/completions', key: 'refusal-key', model: 'm1' },
    { name: 'Good', url: 'https://lyric.example/chat/completions', key: 'good-key', model: 'm2' },
  ] })
  const out = await app.request('/translatelines', { lines: ['line one', 'line two'], lang: 'English' })
  assert.equal(out.ok, true)
  assert.deepEqual([...out.lines], ['first translated', 'second translated'])
  assert.deepEqual(lyricCalls, ['11:-key', '8:-key'])
  // Sab provider 429: user ko saaf error, model naam / HTTP code nahi
  await app.request('/settings', { aiLyricsApis: [
    { name: 'Busy', url: 'https://lyric.example/chat/completions', key: 'busy-key', model: 'm3' },
  ] })
  const fail = await app.request('/translatelines', { lines: ['line one'], lang: 'English' })
  assert.equal(fail.ok, false)
  assert.equal(fail.error, 'The translation service is busy right now. Please try again in a minute.')
})
