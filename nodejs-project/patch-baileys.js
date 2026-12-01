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
  for (const { name, marker, target, replace } of replacements) {
    if (marker && src.includes(marker)) continue
    if (!src.includes(target)) {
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
    name: 'status receipt + class=status ack',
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

patchFile(path.join('Utils', 'history.js'), [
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
  }
])
