const fs = require('fs')
const path = require('path')

const BAILEYS_ROOT = path.join(__dirname, 'node_modules', '@whiskeysockets', 'baileys', 'lib')

function patchFile(relPath, replacements) {
  const filePath = path.join(BAILEYS_ROOT, relPath)
  if (!fs.existsSync(filePath)) {
    throw new Error('[patch-baileys] missing file: ' + filePath)
  }
  let src = fs.readFileSync(filePath, 'utf8')
  let changed = 0
  for (const { name, marker, target, replace, optional } of replacements) {
    if (marker && src.includes(marker)) continue
    if (!src.includes(target)) {
      if (optional) { console.log('[patch-baileys] optional anchor absent (native upstream?): ' + name); continue }
      throw new Error('[patch-baileys] anchor not found for "' + name + '" in ' + relPath)
    }
    src = src.split(target).join(replace)
    changed++
  }
  if (changed > 0) {
    fs.writeFileSync(filePath, src, 'utf8')
    console.log('[patch-baileys] patched ' + relPath + ' (' + changed + ' change(s))')
  } else {
    console.log('[patch-baileys] already patched: ' + relPath)
  }
}

patchFile(path.join('Socket', 'messages-recv.js'), [
  {
    // Per-contact single tick upgrade: purani global condition ko
    // __ayxOneTickFor(jid, participant) se badlo (already-patched installs).
    name: 'single tick per-contact upgrade',
    marker: '__ayxOneTickFor',
    optional: true,
    target: "if (!(globalThis.__ayxOneTickMode && node.tag !== 'status'))",
    replace: "if (!((globalThis.__ayxOneTickFor ? globalThis.__ayxOneTickFor(msg.key.remoteJid, participant) : globalThis.__ayxOneTickMode) && node.tag !== 'status'))"
  },
  {
    // Baileys 7.2.3: receipt answerDecrypted wrapper ke andar hai.
    // Ack wrapper chalega, sirf delivered receipt suppress hoga.
    name: 'single tick mode: suppress auto delivered receipt (baileys 7.2.3)',
    marker: '__ayxOneTickMode',
    optional: true,
    target:
      '                        acked = true;\n' +
      '                        await answerDecrypted(node, () => sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type, \n' +
      '                        // WAWebDeliveryReceiptClassUtils: personal and channel statuses, and group statuses flagged\n' +
      '                        // on the stanza; a wrapped post in a plain <message> gets no class\n' +
      "                        msg.statusKind === 'personal' || msg.statusKind === 'channel' || isGroupStatusStanza(node)\n" +
      "                            ? 'status'\n" +
      '                            : undefined));',
    replace:
      '                        acked = true;\n' +
      "                        await answerDecrypted(node, () => (!((globalThis.__ayxOneTickFor ? globalThis.__ayxOneTickFor(msg.key.remoteJid, participant) : globalThis.__ayxOneTickMode) && node.tag !== 'status') ? sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type, \n" +
      "                        msg.statusKind === 'personal' || msg.statusKind === 'channel' || isGroupStatusStanza(node)\n" +
      "                            ? 'status'\n" +
      '                            : undefined) : Promise.resolve()));'
  },
  {
    // Single tick mode (gateway settings.oneTickMode, mirrored to
    // globalThis.__ayxOneTickMode): suppress Baileys' AUTOMATIC delivered
    // receipt so senders only ever see one tick — even after the chat is
    // opened or replied to. Status receipts stay (hideStatusRead owns
    // those). Runs before the status-ack patch below; on installs where
    // that patch already landed, this target still matches its output.
    name: 'single tick mode: suppress auto delivered receipt (baileys 7.2)',
    marker: '__ayxOneTickMode',
    target:
      '                        acked = true;\n' +
      '                        await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type, \n',
    replace:
      '                        acked = true;\n' +
      "                        if (!((globalThis.__ayxOneTickFor ? globalThis.__ayxOneTickFor(msg.key.remoteJid, participant) : globalThis.__ayxOneTickMode) && node.tag !== 'status')) await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type, \n"
  },
  {
    name: 'single tick mode: suppress auto delivered receipt (legacy)',
    marker: '__ayxOneTickMode',
    optional: true,
    target:
      '                        acked = true;\n' +
      '                        await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type);',
    replace:
      '                        acked = true;\n' +
      "                        if (!(globalThis.__ayxOneTickMode && node.tag !== 'status')) {\n" +
      '                            await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type);\n' +
      '                        }'
  },
  {
    optional: true,
    name: 'status receipt + class=status ack',
    marker: "if (node.tag === 'status') {\n                            await sendMessageAck(node)",
    target:
      '                        acked = true;\n' +
      "                        if (!(globalThis.__ayxOneTickMode && node.tag !== 'status')) {\n" +
      '                            await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type);\n' +
      '                        }',
    replace:
      '                        acked = true;\n' +
      "                        if (!(globalThis.__ayxOneTickMode && node.tag !== 'status')) {\n" +
      '                            await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type);\n' +
      '                        }\n' +
      "                        if (node.tag === 'status') {\n" +
      "                            await sendMessageAck(node).catch(ackErr => logger.debug({ ackErr }, 'status ack optional err'));\n" +
      '                        }'
  },
  {
    optional: true,
    name: 'status receipt + class=status ack (legacy anchor)',
    marker: "if (node.tag === 'status') {\n                            await sendMessageAck(node)",
    target:
      '                        acked = true;\n' +
      '                        await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type);',
    replace:
      '                        acked = true;\n' +
      '                        await sendReceipt(msg.key.remoteJid, participant, [msg.key.id], type);\n' +
      "                        if (node.tag === 'status') {\n" +
      "                            await sendMessageAck(node).catch(ackErr => logger.debug({ ackErr }, 'status ack optional err'));\n" +
      '                        }'
  },
  {
    optional: true,
    name: 'normalize top-level status remoteJid',
    marker: "if (node.tag === 'status' && msg.key?.remoteJid && !isJidStatusBroadcast",
    target:
      '                cleanMessage(msg, authState.creds.me.id, authState.creds.me.lid);',
    replace:
      "                if (node.tag === 'status' && msg.key?.remoteJid && !isJidStatusBroadcast(msg.key.remoteJid) && !isJidGroup(msg.key.remoteJid) && !isJidNewsletter(msg.key.remoteJid)) {\n" +
      '                    msg.key.participant = msg.key.participant || msg.key.remoteJid;\n' +
      "                    msg.key.remoteJid = 'status@broadcast';\n" +
      '                    msg.broadcast = true;\n' +
      '                }\n' +
      '                cleanMessage(msg, authState.creds.me.id, authState.creds.me.lid);'
  },
  {
    optional: true,
    name: 'handleStatus + offlineNodeProcessor',
    marker: "['status', handleStatus]",
    target:
      '    const offlineNodeProcessor = makeOfflineNodeProcessor(new Map([\n' +
      "        ['message', handleMessage],\n" +
      "        ['call', handleCall],\n" +
      "        ['receipt', handleReceipt],\n" +
      "        ['notification', handleNotification]\n" +
      '    ]), {',
    replace:
      '    const handleStatus = async (node) => {\n' +
      '        try {\n' +
      "            if (getBinaryNodeChild(node, 'enc') || getBinaryNodeChild(node, 'plaintext')) {\n" +
      '                await handleMessage(node);\n' +
      '            }\n' +
      '            else {\n' +
      '                await sendMessageAck(node);\n' +
      '            }\n' +
      '        }\n' +
      '        catch (error) {\n' +
      "            onUnexpectedError(error, 'handling status stanza');\n" +
      '            await sendMessageAck(node, NACK_REASONS.UnhandledError).catch(() => {});\n' +
      '        }\n' +
      '    };\n' +
      '    const offlineNodeProcessor = makeOfflineNodeProcessor(new Map([\n' +
      "        ['message', handleMessage],\n" +
      "        ['call', handleCall],\n" +
      "        ['receipt', handleReceipt],\n" +
      "        ['notification', handleNotification],\n" +
      "        ['status', handleStatus]\n" +
      '    ]), {'
  },
  {
    optional: true,
    name: 'handleReceipt status@broadcast list/item/participant support',
    marker: 'AYX_STATUS_RECEIPT_PATCH',
    target:
      '        const ids = [attrs.id];\n' +
      '        if (Array.isArray(content)) {\n' +
      "            const items = getBinaryNodeChildren(content[0], 'item');\n" +
      '            ids.push(...items.map(i => i.attrs.id));\n' +
      '        }\n' +
      '        try {\n' +
      '            await Promise.all([\n' +
      '                receiptMutex.mutex(async () => {\n' +
      '                    const status = getStatusFromReceiptType(attrs.type);\n' +
      "                    if (typeof status !== 'undefined' &&\n" +
      '                        // basically, we only want to know when a message from us has been delivered to/read by the other person\n' +
      '                        // or another device of ours has read some messages\n' +
      '                        (status >= proto.WebMessageInfo.Status.SERVER_ACK || !isNodeFromMe)) {\n' +
      '                        if (isJidGroup(remoteJid) || isJidStatusBroadcast(remoteJid)) {\n' +
      '                            if (attrs.participant) {\n' +
      "                                const updateKey = status === proto.WebMessageInfo.Status.DELIVERY_ACK ? 'receiptTimestamp' : 'readTimestamp';\n" +
      "                                ev.emit('message-receipt.update', ids.map(id => ({\n" +
      '                                    key: { ...key, id },\n' +
      '                                    receipt: {\n' +
      '                                        userJid: jidNormalizedUser(attrs.participant),\n' +
      '                                        [updateKey]: +attrs.t\n' +
      '                                    }\n' +
      '                                })));\n' +
      '                            }\n' +
      '                        }',
    replace:
      '        // AYX_STATUS_RECEIPT_PATCH: collect direct & nested <item>/<user>/<participant> receipts including status@broadcast viewer lists\n' +
      '        const itemNodes = [];\n' +
      '        if (Array.isArray(content)) {\n' +
      '            for (const ch of content) {\n' +
      '                if (!ch) continue;\n' +
      "                if (ch.tag === 'item' || ch.tag === 'user' || ch.tag === 'participant') itemNodes.push(ch);\n" +
      '                if (Array.isArray(ch.content)) {\n' +
      "                    itemNodes.push(...getBinaryNodeChildren(ch, 'item'));\n" +
      "                    itemNodes.push(...getBinaryNodeChildren(ch, 'user'));\n" +
      "                    itemNodes.push(...getBinaryNodeChildren(ch, 'participant'));\n" +
      '                }\n' +
      '            }\n' +
      '        }\n' +
      '        const ids = [attrs.id, ...itemNodes.map(i => i?.attrs?.id)].filter(Boolean);\n' +
      '        try {\n' +
      '            await Promise.all([\n' +
      '                receiptMutex.mutex(async () => {\n' +
      '                    const status = getStatusFromReceiptType(attrs.type);\n' +
      '                    const isStatusReceipt = isJidStatusBroadcast(remoteJid) || isJidStatusBroadcast(attrs.recipient);\n' +
      "                    if (typeof status !== 'undefined' &&\n" +
      '                        // basically, we only want to know when a message from us has been delivered to/read by the other person\n' +
      '                        // or another device of ours has read some messages\n' +
      '                        (status >= proto.WebMessageInfo.Status.SERVER_ACK || !isNodeFromMe)) {\n' +
      '                        if (isJidGroup(remoteJid) || isStatusReceipt) {\n' +
      "                            const updateKey = status === proto.WebMessageInfo.Status.DELIVERY_ACK ? 'receiptTimestamp' : (status === proto.WebMessageInfo.Status.PLAYED ? 'playedTimestamp' : 'readTimestamp');\n" +
      '                            const entries = [];\n' +
      '                            const baseTs = +(attrs.t || 0);\n' +
      '                            const baseParticipant = attrs.participant || attrs.participant_lid || attrs.participant_pn || attrs.sender_pn || (!isJidGroup(attrs.from) && !isJidStatusBroadcast(attrs.from) ? attrs.from : undefined);\n' +
      '                            if (attrs.id && baseParticipant) {\n' +
      '                                entries.push({ id: attrs.id, viewer: baseParticipant, t: baseTs, type: attrs.type });\n' +
      '                            }\n' +
      '                            for (const it of itemNodes) {\n' +
      '                                const ia = it?.attrs || {};\n' +
      '                                const iid = ia.id || attrs.id;\n' +
      '                                const iviewer = ia.participant || ia.participant_lid || ia.participant_pn || ia.user_jid || ia.jid || ia.sender_pn || baseParticipant;\n' +
      '                                if (!iid || !iviewer) continue;\n' +
      '                                entries.push({ id: iid, viewer: iviewer, t: +(ia.t || attrs.t || 0), type: ia.type || attrs.type });\n' +
      '                            }\n' +
      '                            if (entries.length) {\n' +
      '                                const effRemote = isJidStatusBroadcast(attrs.recipient) ? attrs.recipient : remoteJid;\n' +
      "                                ev.emit('message-receipt.update', entries.map(e => {\n" +
      '                                    const eStatus = getStatusFromReceiptType(e.type) ?? status;\n' +
      "                                    const eKey = eStatus === proto.WebMessageInfo.Status.DELIVERY_ACK ? 'receiptTimestamp' : (eStatus === proto.WebMessageInfo.Status.PLAYED ? 'playedTimestamp' : 'readTimestamp');\n" +
      '                                    return {\n' +
      '                                        key: { ...key, remoteJid: effRemote, id: e.id },\n' +
      '                                        receipt: {\n' +
      '                                            userJid: jidNormalizedUser(e.viewer),\n' +
      '                                            [eKey]: e.t\n' +
      '                                        }\n' +
      '                                    };\n' +
      '                                }));\n' +
      '                            }\n' +
      '                        }'
  },
  {
    optional: true,
    name: 'ws CB:status listener',
    marker: "ws.on('CB:status'",
    target:
      "    ws.on('CB:notification', async (node) => {\n" +
      "        await processNode('notification', node, 'handling notification', handleNotification);\n" +
      '    });',
    replace:
      "    ws.on('CB:notification', async (node) => {\n" +
      "        await processNode('notification', node, 'handling notification', handleNotification);\n" +
      '    });\n' +
      "    ws.on('CB:status', async (node) => {\n" +
      "        await processNode('status', node, 'handling status stanza', handleStatus).catch(error => onUnexpectedError(error, 'handling status stanza'));\n" +
      '    });'
  }
])

patchFile(path.join('Utils', 'decode-wa-message.js'), [
  {
    name: 'isMeLid for broadcast participant',
    marker: 'const isParticipantMe = isMe(participant) || isMeLid(participant);',
    target: '        const isParticipantMe = isMe(participant);',
    replace: '        const isParticipantMe = isMe(participant) || isMeLid(participant);'
  }
])

patchFile(path.join('Defaults', 'index.js'), [{
  name: 'accept recent conversation history from the paired phone',
  marker: '    proto.HistorySync.HistorySyncType.RECENT_CONVERSATIONS_ON_DEMAND,',
  target: '    proto.HistorySync.HistorySyncType.ON_DEMAND,',
  replace: '    proto.HistorySync.HistorySyncType.ON_DEMAND,\n    proto.HistorySync.HistorySyncType.RECENT_CONVERSATIONS_ON_DEMAND,'
}])

patchFile(path.join('Utils', 'history.js'), [
  {
    name: 'unpack recent conversations like other conversation history',
    marker: 'case proto.HistorySync.HistorySyncType.RECENT_CONVERSATIONS_ON_DEMAND:',
    target: '        case proto.HistorySync.HistorySyncType.ON_DEMAND:',
    replace: '        case proto.HistorySync.HistorySyncType.RECENT_CONVERSATIONS_ON_DEMAND:\n        case proto.HistorySync.HistorySyncType.ON_DEMAND:'
  },
  {
    name: 'retain the containing conversation for history keys without a remote JID',
    marker: 'message.key.remoteJid = chatId;',
    target: '                    const message = item.message;\n                    messages.push(message);',
    replace: '                    const message = item.message;\n' +
      '                    if (!message?.key) continue;\n' +
      '                    if (!message.key.remoteJid) message.key.remoteJid = chatId;\n' +
      '                    messages.push(message);'
  },
  {
    name: 'extract statusV3Messages from HistorySync',
    marker: 'Array.isArray(item.statusV3Messages)',
    target:
      '        case proto.HistorySync.HistorySyncType.PUSH_NAME:\n' +
      '            for (const c of item.pushnames) {\n' +
      '                contacts.push({ id: c.id, notify: c.pushname });\n' +
      '            }\n' +
      '            break;\n' +
      '    }',
    replace:
      '        case proto.HistorySync.HistorySyncType.PUSH_NAME:\n' +
      '            for (const c of item.pushnames) {\n' +
      '                contacts.push({ id: c.id, notify: c.pushname });\n' +
      '            }\n' +
      '            break;\n' +
      '    }\n' +
      '    if (Array.isArray(item.statusV3Messages) && item.statusV3Messages.length) {\n' +
      '        for (const msg of item.statusV3Messages) {\n' +
      '            if (msg) {\n' +
      "                if (msg.key && !msg.key.remoteJid) {\n" +
      "                    msg.key.remoteJid = 'status@broadcast';\n" +
      '                }\n' +
      '                messages.push(msg);\n' +
      '            }\n' +
      '        }\n' +
      '    }'
  }
])

patchFile(path.join('Socket', 'messages-send.js'), [
  {
    name: 'chunk getUSyncDevices toFetch batches of 50',
    marker: 'const USYNC_BATCH = 50;',
    target:
      "        const query = new USyncQuery().withContext('message').withDeviceProtocol().withLIDProtocol();\n" +
      '        for (const jid of toFetch) {\n' +
      '            query.withUser(new USyncUser().withId(jid)); // todo: investigate - the idea here is that <user> should have an inline lid field with the lid being the pn equivalent\n' +
      '        }\n' +
      '        const result = await sock.executeUSyncQuery(query);',
    replace:
      '        const USYNC_BATCH = 50;\n' +
      '        const mergedList = [];\n' +
      '        for (let i = 0; i < toFetch.length; i += USYNC_BATCH) {\n' +
      "            const query = new USyncQuery().withContext('message').withDeviceProtocol().withLIDProtocol();\n" +
      '            for (const jid of toFetch.slice(i, i + USYNC_BATCH)) {\n' +
      '                query.withUser(new USyncUser().withId(jid)); // todo: investigate - the idea here is that <user> should have an inline lid field with the lid being the pn equivalent\n' +
      '            }\n' +
      '            const part = await sock.executeUSyncQuery(query);\n' +
      '            if (part && Array.isArray(part.list)) {\n' +
      '                mergedList.push(...part.list);\n' +
      '            }\n' +
      '        }\n' +
      '        const result = mergedList.length ? { list: mergedList } : undefined;'
  },
  {
    name: 'chunk assertSessions wireJids batches of 50',
    marker: 'const SESS_BATCH = 50;',
    target:
      '            const result = await query({\n' +
      "                tag: 'iq',\n" +
      '                attrs: {\n' +
      "                    xmlns: 'encrypt',\n" +
      "                    type: 'get',\n" +
      '                    to: S_WHATSAPP_NET\n' +
      '                },\n' +
      '                content: [\n' +
      '                    {\n' +
      "                        tag: 'key',\n" +
      '                        attrs: {},\n' +
      '                        content: wireJids.map(jid => {\n' +
      '                            const attrs = { jid };\n' +
      '                            if (force)\n' +
      "                                attrs.reason = 'identity';\n" +
      "                            return { tag: 'user', attrs };\n" +
      '                        })\n' +
      '                    }\n' +
      '                ]\n' +
      '            });\n' +
      '            await parseAndInjectE2ESessions(result, signalRepository);\n' +
      '            didFetchNewSession = true;',
    replace:
      '            const SESS_BATCH = 50;\n' +
      '            for (let i = 0; i < wireJids.length; i += SESS_BATCH) {\n' +
      '                const batchJids = wireJids.slice(i, i + SESS_BATCH);\n' +
      '                const result = await query({\n' +
      "                    tag: 'iq',\n" +
      '                    attrs: {\n' +
      "                        xmlns: 'encrypt',\n" +
      "                        type: 'get',\n" +
      '                        to: S_WHATSAPP_NET\n' +
      '                    },\n' +
      '                    content: [\n' +
      '                        {\n' +
      "                            tag: 'key',\n" +
      '                            attrs: {},\n' +
      '                            content: batchJids.map(jid => {\n' +
      '                                const attrs = { jid };\n' +
      '                                if (force)\n' +
      "                                    attrs.reason = 'identity';\n" +
      "                                return { tag: 'user', attrs };\n" +
      '                            })\n' +
      '                        }\n' +
      '                    ]\n' +
      '                });\n' +
      '                await parseAndInjectE2ESessions(result, signalRepository);\n' +
      '                didFetchNewSession = true;\n' +
      '            }'
  },
  {
    name: 'skip exact sender device in status@broadcast senderKey recipients',
    marker: 'if (isStatus && (deviceJid === meId || (meLid && deviceJid === meLid)))',
    target:
      '                    const senderKeyRecipients = [];\n' +
      '                    const anyDeviceHasKey = devices.some(device => !!senderKeyMap[device.jid]);\n' +
      '                    for (const device of devices) {\n' +
      '                        const deviceJid = device.jid;\n' +
      '                        const hasKey = !!senderKeyMap[deviceJid];',
    replace:
      '                    const senderKeyRecipients = [];\n' +
      '                    const anyDeviceHasKey = devices.some(device => !!senderKeyMap[device.jid]);\n' +
      '                    for (const device of devices) {\n' +
      '                        const deviceJid = device.jid;\n' +
      '                        if (isStatus && (deviceJid === meId || (meLid && deviceJid === meLid))) {\n' +
      '                            continue;\n' +
      '                        }\n' +
      '                        const hasKey = !!senderKeyMap[deviceJid];'
  }
])

patchFile(path.join('Utils', 'media-image.js'), [
  {
    // DP fix ka dusra hissa: getImageProcessingLibrary khud throw
    // karta hai jab sharp/jimp dono missing hon — generateProfilePicture
    // ka fallback tabhi chalega jab ye khali object de, throw na kare.
    name: 'image lib missing = empty object, never throw',
    marker: 'AYX_NO_IMAGE_LIB_EMPTY',
    target: "    throw new Boom('No image processing library available');",
    replace: '    return {}; // AYX_NO_IMAGE_LIB_EMPTY'
  }
])

patchFile(path.join('Utils', 'messages-media.js'), [
  {
    name: 'pass onProgress and stat file size in uploadWithNodeHttp',
    optional: true,
    marker: 'onProgress }, redirectCount = 0) => {',
    target: 'export const uploadWithNodeHttp = async ({ url, filePath, headers, timeoutMs = DEFAULT_UPLOAD_IDLE_TIMEOUT_MS, agent }, redirectCount = 0) => {',
    replace:
      'export const uploadWithNodeHttp = async ({ url, filePath, headers, timeoutMs = DEFAULT_UPLOAD_IDLE_TIMEOUT_MS, agent, onProgress }, redirectCount = 0) => {\n' +
      '    let totalBytes = 0;\n' +
      "    if (typeof onProgress === 'function') {\n" +
      '        try {\n' +
      '            totalBytes = (await fs.stat(filePath)).size;\n' +
      '        } catch {}\n' +
      '    }'
  },
  {
    name: 'preserve onProgress on uploadWithNodeHttp redirect (baileys 7.3+)',
    optional: true,
    marker: 'toHeaderRecord(headersForRedirect(headers, url, newUrl)),\n                    timeoutMs,\n                    agent,\n                    onProgress',
    target:
      '                resolve(uploadWithNodeHttp({\n' +
      '                    url: newUrl,\n' +
      '                    filePath,\n' +
      '                    headers: toHeaderRecord(headersForRedirect(headers, url, newUrl)),\n' +
      '                    timeoutMs,\n' +
      '                    agent\n' +
      '                }, redirectCount + 1));',
    replace:
      '                resolve(uploadWithNodeHttp({\n' +
      '                    url: newUrl,\n' +
      '                    filePath,\n' +
      '                    headers: toHeaderRecord(headersForRedirect(headers, url, newUrl)),\n' +
      '                    timeoutMs,\n' +
      '                    agent,\n' +
      '                    onProgress\n' +
      '                }, redirectCount + 1));'
  },
  {
    name: 'preserve onProgress on uploadWithNodeHttp redirect',
    optional: true,
    marker: '                    agent,\n' + '                    onProgress\n' + '                }, redirectCount + 1));',
    target:
      '                resolve(uploadWithNodeHttp({\n' +
      '                    url: newUrl,\n' +
      '                    filePath,\n' +
      '                    headers,\n' +
      '                    timeoutMs,\n' +
      '                    agent\n' +
      '                }, redirectCount + 1));',
    replace:
      '                resolve(uploadWithNodeHttp({\n' +
      '                    url: newUrl,\n' +
      '                    filePath,\n' +
      '                    headers,\n' +
      '                    timeoutMs,\n' +
      '                    agent,\n' +
      '                    onProgress\n' +
      '                }, redirectCount + 1));'
  },
  {
    name: 'emit upload chunk byte progress from stream in uploadWithNodeHttp',
    marker: '// AYX_UPLOAD_PROGRESS_STREAM',
    target:
      '        const stream = createReadStream(filePath);\n' +
      '        // pipe() leaves the source open when the request closes early (timeout, error), so a\n' +
      '        // stalled upload would keep its file descriptor and buffered data\n' +
      "        req.on('close', () => {\n" +
      '            if (!stream.readableEnded) {\n' +
      '                stream.destroy();\n' +
      '            }\n' +
      '        });\n' +
      '        stream.pipe(req);',
    replace:
      '        const stream = createReadStream(filePath);\n' +
      '        // pipe() leaves the source open when the request closes early (timeout, error), so a\n' +
      '        // stalled upload would keep its file descriptor and buffered data\n' +
      "        req.on('close', () => {\n" +
      '            if (!stream.readableEnded) {\n' +
      '                stream.destroy();\n' +
      '            }\n' +
      '        });\n' +
      '        // AYX_UPLOAD_PROGRESS_STREAM\n' +
      "        if (typeof onProgress === 'function') {\n" +
      '            let sentBytes = 0;\n' +
      '            try { onProgress(0, totalBytes); } catch {}\n' +
      "            stream.on('data', (chunk) => {\n" +
      '                sentBytes += chunk.length;\n' +
      '                try { onProgress(sentBytes, totalBytes); } catch {}\n' +
      '            });\n' +
      '        }\n' +
      '        stream.pipe(req);'
  },
  {
    // BUG FIX (2026-12-19, "send failed: newsletter is not defined"): the
    // old patch REPLACED `newsletter` with `onProgress` in the destructure,
    // but the function body still reads `newsletter` (upload host/path
    // choice) — every media upload threw ReferenceError. Keep BOTH params.
    // This entry repairs installs already carrying the broken patch.
    name: 'restore newsletter param in getWAUploadToServer (broken-patch upgrade)',
    marker: '{ mediaType, fileEncSha256B64, timeoutMs, newsletter, onProgress }',
    optional: true,
    target:
      'export const getWAUploadToServer = ({ customUploadHosts, fetchAgent, logger, options }, refreshMediaConn) => {\n' +
      '    return async (filePath, { mediaType, fileEncSha256B64, timeoutMs, onProgress }) => {',
    replace:
      'export const getWAUploadToServer = ({ customUploadHosts, fetchAgent, logger, options }, refreshMediaConn) => {\n' +
      '    return async (filePath, { mediaType, fileEncSha256B64, timeoutMs, newsletter, onProgress }) => {'
  },
  {
    name: 'accept onProgress in getWAUploadToServer',
    marker: '{ mediaType, fileEncSha256B64, timeoutMs, newsletter, onProgress }',
    target:
      'export const getWAUploadToServer = ({ customUploadHosts, fetchAgent, logger, options }, refreshMediaConn) => {\n' +
      '    return async (filePath, { mediaType, fileEncSha256B64, timeoutMs, newsletter }) => {',
    replace:
      'export const getWAUploadToServer = ({ customUploadHosts, fetchAgent, logger, options }, refreshMediaConn) => {\n' +
      '    return async (filePath, { mediaType, fileEncSha256B64, timeoutMs, newsletter, onProgress }) => {'
  },
  {
    // DP fix (2026-12-22, Appteka report "can't change profile
    // picture"): generateProfilePicture throws 'No image processing
    // library available' when neither sharp nor jimp is installed —
    // gateway deps me dono nahi hain, isliye har DP change fail tha.
    // App pehle hi 720px square JPEG crop karke bhejta hai, to lib
    // na ho to buffer as-is use karo, throw kabhi nahi.
    name: 'profile picture fallback without sharp/jimp (buffer as-is)',
    marker: 'AYX_DP_NO_IMAGE_LIB_FALLBACK',
    target:
      "    else {\n" +
      "        throw new Boom('No image processing library available');\n" +
      "    }\n" +
      "    return {\n" +
      "        img: await img\n" +
      "    };",
    replace:
      "    else {\n" +
      "        // AYX_DP_NO_IMAGE_LIB_FALLBACK: caller (app) already sends a\n" +
      "        // square cropped JPEG; use it as-is instead of throwing.\n" +
      "        img = buffer;\n" +
      "    }\n" +
      "    return {\n" +
      "        img: await img\n" +
      "    };"
  },
  {
    name: 'forward onProgress from getWAUploadToServer to uploadMedia (baileys 7.3+)',
    optional: true,
    marker: '                    agent,\n' + '                    onProgress\n' + '                }, logger);',
    target:
      '                result = await uploadMedia({\n' +
      '                    url,\n' +
      '                    filePath,\n' +
      '                    headers,\n' +
      '                    timeoutMs,\n' +
      '                    agent\n' +
      '                }, logger);',
    replace:
      '                result = await uploadMedia({\n' +
      '                    url,\n' +
      '                    filePath,\n' +
      '                    headers,\n' +
      '                    timeoutMs,\n' +
      '                    agent,\n' +
      '                    onProgress\n' +
      '                }, logger);'
  },
  {
    name: 'forward onProgress from getWAUploadToServer to uploadMedia',
    optional: true,
    marker: '                    agent: fetchAgent,\n' + '                    onProgress',
    target:
      '                result = await uploadMedia({\n' +
      '                    url,\n' +
      '                    filePath,\n' +
      '                    headers,\n' +
      '                    timeoutMs,\n' +
      '                    agent: fetchAgent\n' +
      '                }, logger);',
    replace:
      '                result = await uploadMedia({\n' +
      '                    url,\n' +
      '                    filePath,\n' +
      '                    headers,\n' +
      '                    timeoutMs,\n' +
      '                    agent: fetchAgent,\n' +
      '                    onProgress\n' +
      '                }, logger);'
  }
])

// WhatsAyX linked-device name: Baileys getPlatformType falls back to
// CHROME for unrecognized browser[1] (and UNKNOWN=0 is falsy, so even
// 'unknown' became CHROME). Map unknown -> UNKNOWN (0) with ?? so
// Linked Devices shows only the slot0 name (WhatsAyX), generic icon.
patchFile(path.join('Utils', 'validate-connection.js'), [
  {
    name: 'platform type unknown not chrome',
    marker: 'PlatformType.UNKNOWN',
    target:
      '    return (proto.DeviceProps.PlatformType[platformType] ||\n' +
      '        proto.DeviceProps.PlatformType.CHROME);',
    replace:
      '    return (proto.DeviceProps.PlatformType[platformType] ??\n' +
      '        proto.DeviceProps.PlatformType.UNKNOWN);'
  }
])
