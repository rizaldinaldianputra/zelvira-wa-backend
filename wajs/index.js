const express = require('express');
const { Client, LocalAuth, MessageMedia } = require('whatsapp-web.js');
const qrcode = require('qrcode-terminal');
const cors = require('cors');
const http = require('http');
const { Server } = require('socket.io');
const fs = require('fs');
const path = require('path');
require('dotenv').config();

const app = express();
const port = process.env.PORT || 3001;
const BACKEND_URL = process.env.BACKEND_URL || 'http://host.docker.internal:8080';

const server = http.createServer(app);
const io = new Server(server, { cors: { origin: '*', methods: ['GET', 'POST'] } });

app.use(cors());
app.use(express.json({ limit: '50mb' }));

// Global store for sessions
// sessions Map: sessionId -> { client, status, qr, phone }
const sessions = new Map();

// Global cache for recent LID messages to allow replying
const recentLidMessages = new Map();

function formatWhatsAppNumber(number) {
    if (!number) return '';
    const raw = String(number).trim();
    // If it already contains an @ symbol, it is a valid JID (e.g. @c.us, @g.us, @lid). Preserve dots!
    if (raw.includes('@')) return raw.replace(/\s+/g, '');
    let num = raw.replace(/[\s\-().]/g, '');
    num = num.replace(/^\+/, '');
    if (num.startsWith('0')) num = '62' + num.substring(1);
    else if (!num.startsWith('62')) num = '62' + num;
    return num + '@c.us';
}

function getErrorMessage(error) {
    console.error('FULL ERROR DUMP:', error, typeof error);
    if (error && error.stack) console.error(error.stack);

    if (typeof error === 'string') return error;
    if (error.message && typeof error.message === 'string') return error.message;
    if (error.text && typeof error.text === 'string') return error.text;
    try { return JSON.stringify(error); } catch { return String(error); }
}

function isDetachedFrameError(errMsg) {
    if (!errMsg) return false;
    return errMsg.includes('detached Frame') ||
        errMsg.includes('Target closed') ||
        errMsg.includes('Session closed') ||
        errMsg.includes('Execution context was destroyed');
}

async function simulateHumanTyping(client, chatId) {
    try {
        const chat = await client.getChatById(chatId);
        if (chat && typeof chat.sendStateTyping === 'function') {
            await chat.sendStateTyping();
            const typingMs = 1500 + Math.floor(Math.random() * 1800);
            await new Promise(resolve => setTimeout(resolve, typingMs));
            if (typeof chat.clearState === 'function') {
                await chat.clearState();
            }
        }
    } catch {
        // Ignore typing simulation errors on unsupported/new chats
    }
}

async function recoverSession(sessionId) {
    const existing = sessions.get(sessionId);
    if (existing) {
        if (existing.status === 'RECONNECTING') return;
        existing.status = 'RECONNECTING';
        try {
            if (existing.client) await existing.client.destroy();
        } catch {
            // ignore destroy error on broken page
        }
        sessions.delete(sessionId);
    }
    console.log(`[SESSION-${sessionId}] Detached browser frame detected. Auto-reinitializing session...`);
    setTimeout(() => {
        initSession(sessionId);
    }, 1000);
}

async function postWebhookLog(payload) {
    try {
        const res = await fetch(`${BACKEND_URL}/api/v1/webhook/wa-log`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!res.ok) console.error(`[WEBHOOK] Backend returned ${res.status}`);
    } catch (err) {
        console.error('[WEBHOOK] Could not reach backend:', err.message);
    }
}

async function syncContactsToBackend(sessionId, client) {
    try {
        console.log(`[SESSION-${sessionId}] Syncing WhatsApp contacts to backend...`);
        const rawContacts = await client.getContacts();
        const uniqueMap = new Map();

        for (const c of rawContacts) {
            if (!c || c.isGroup || c.isMe || c.isUser === false) continue;
            if (!c.id || c.id.server !== 'c.us') continue;
            if (!c.isMyContact) continue;

            // For @c.us contacts, id.user is the canonical WhatsApp phone number; skip >14 digits (LIDs)
            const jidDigits = String(c.id.user || '').replace(/\D/g, '');
            const numDigits = String(c.number || '').replace(/\D/g, '');
            const phone = (jidDigits.length >= 8 && jidDigits.length <= 14)
                ? jidDigits
                : (numDigits.length >= 8 && numDigits.length <= 14 ? numDigits : '');
            if (!phone) continue;

            const name = String(c.name || c.pushname || c.shortName || phone).trim() || phone;
            if (!uniqueMap.has(phone)) {
                uniqueMap.set(phone, { name, phoneNumber: phone });
            }
        }

        const contacts = Array.from(uniqueMap.values());
        console.log(`[SESSION-${sessionId}] Found ${contacts.length} saved WA contacts. Sending to backend...`);

        const res = await fetch(`${BACKEND_URL}/api/v1/webhook/wa-contacts-sync`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ sessionId, contacts })
        });
        if (!res.ok) {
            console.error(`[CONTACT-SYNC] Backend returned ${res.status}`);
            return { ok: false, count: contacts.length };
        }
        const data = await res.json().catch(() => ({}));
        console.log(`[SESSION-${sessionId}] Contact sync complete:`, data);
        io.emit('contacts_synced', { sessionId, ...data });
        return { ok: true, count: contacts.length, ...data };
    } catch (err) {
        console.error(`[SESSION-${sessionId}] Contact sync error:`, err.message);
        return { ok: false, error: err.message };
    }
}

function removeSingletonLocks(dirPath) {
    try {
        if (!fs.existsSync(dirPath)) return;
        const entries = fs.readdirSync(dirPath);
        for (const entry of entries) {
            if (entry.startsWith('Singleton')) {
                const fullPath = path.join(dirPath, entry);
                try {
                    fs.unlinkSync(fullPath);
                    console.log(`[SESSION] Removed stale lock ${entry} at ${fullPath}`);
                } catch (err) {
                    // ignore if already gone
                }
            }
        }
    } catch (e) {
        // ignore
    }
}

function resolveChromeExecutablePath() {
    const candidates = [
        process.env.PUPPETEER_EXECUTABLE_PATH,
        'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
        'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
        process.env.LOCALAPPDATA ? path.join(process.env.LOCALAPPDATA, 'Google', 'Chrome', 'Application', 'chrome.exe') : null,
        'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
        'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
        '/usr/bin/google-chrome',
        '/usr/bin/chromium',
        '/usr/bin/chromium-browser',
    ].filter(Boolean);

    for (const candidate of candidates) {
        try {
            if (fs.existsSync(candidate)) {
                return candidate;
            }
        } catch {
            // ignore
        }
    }
    return undefined;
}

// Helper to initialize a session (with auto-retry on transient WhatsApp Web inject errors)
function initSession(sessionId, retryCount = 0) {
    if (sessions.has(sessionId) && retryCount === 0) {
        const existing = sessions.get(sessionId);
        if (existing.status !== 'ERROR' && existing.status !== 'DISCONNECTED') {
            return existing;
        }
        try { existing.client.destroy(); } catch {}
        sessions.delete(sessionId);
    }

    console.log(`[SESSION] Initializing session: ${sessionId}${retryCount > 0 ? ` (retry ${retryCount})` : ''}`);

    // Fix for Puppeteer SingletonLock error when container restarts uncleanly
    const folderPath = path.join(__dirname, '.wwebjs_auth', `session-${sessionId}`);
    removeSingletonLocks(folderPath);

    const executablePath = resolveChromeExecutablePath();
    if (executablePath) {
        console.log(`[SESSION-${sessionId}] Using browser: ${executablePath}`);
    }

    const puppeteerConfig = {
        headless: true,
        args: [
            '--no-sandbox',
            '--disable-setuid-sandbox',
            '--disable-dev-shm-usage',
            '--disable-gpu',
            '--disable-blink-features=AutomationControlled'
        ]
    };
    if (executablePath) {
        puppeteerConfig.executablePath = executablePath;
    }

    const client = new Client({
        authStrategy: new LocalAuth({ clientId: sessionId }),
        authTimeoutMs: 60000,
        bypassCSP: true,
        puppeteer: puppeteerConfig
    });

    const sessionData = { client, status: 'STARTING', qr: '', phone: null, error: null };
    sessions.set(sessionId, sessionData);

    client.on('qr', (qr) => {
        console.log(`[SESSION-${sessionId}] New QR Code generated`);
        sessionData.status = 'QR';
        sessionData.qr = qr;
        io.emit('qr', { sessionId, qr });
    });

    client.on('authenticated', () => {
        console.log(`[SESSION-${sessionId}] Authenticated! Linking device...`);
        sessionData.status = 'AUTHENTICATING';
        sessionData.qr = '';
    });

    client.on('auth_failure', (msg) => {
        console.error(`[SESSION-${sessionId}] Auth failure:`, msg);
        sessionData.status = 'ERROR';
        sessionData.error = msg || 'Authentication failed';
        sessionData.qr = '';
    });

    client.on('ready', () => {
        const phone = client.info?.wid?.user;
        console.log(`[SESSION-${sessionId}] READY! Phone: ${phone}`);
        sessionData.status = 'READY';
        sessionData.qr = '';
        sessionData.phone = phone;
        io.emit('ready', { sessionId, phone });
        setTimeout(() => {
            syncContactsToBackend(sessionId, client);
        }, 3000);
    });

    client.on('disconnected', (reason) => {
        console.log(`[SESSION-${sessionId}] Disconnected: ${reason}`);
        sessionData.status = 'DISCONNECTED';
        sessionData.qr = '';
        io.emit('disconnected', { sessionId, reason });
    });

    // Use message_create to catch both incoming and outgoing messages
    client.on('message_create', async msg => {
        const from = msg.from;
        const body = msg.body;
        console.log(`[SESSION-${sessionId} RECEIVED] From: ${from} | Body: ${body}`);

        if (from && from.includes('@lid')) {
            recentLidMessages.set(from, msg);
        }

        let contactName = '';
        let replyNumber = from; // default fallback
        try {
            const contact = await msg.getContact();
            contactName = contact.name || contact.pushname || '';
            if (contact.number && !from.includes('@lid')) {
                replyNumber = contact.number;
            }
        } catch (e) {
            console.error('[CONTACT] Failed to get contact info:', e.message);
        }

        // Resolve @lid to actual phone number (@c.us) via whatsapp-web.js getContactLidAndPhone
        if (replyNumber && replyNumber.includes('@lid')) {
            try {
                const resolved = await client.getContactLidAndPhone([replyNumber]);
                if (Array.isArray(resolved) && resolved[0]?.pn) {
                    replyNumber = resolved[0].pn;
                }
            } catch (e) {
                console.error('[LID-RESOLVE] Failed:', e.message);
            }
        }

        let resolvedTo = msg.to;
        if (msg.fromMe && resolvedTo && resolvedTo.includes('@lid')) {
            try {
                const resolved = await client.getContactLidAndPhone([resolvedTo]);
                if (Array.isArray(resolved) && resolved[0]?.pn) {
                    resolvedTo = resolved[0].pn;
                }
            } catch (e) {
                // ignore
            }
        }

        // Normalise replyNumber to @c.us format
        const replyJid = formatWhatsAppNumber(replyNumber);
        console.log(`[SESSION-${sessionId}] Reply JID resolved: ${replyJid} (raw from: ${from})`);

        io.emit('message', {
            sessionId,
            id: msg.id.id,
            text: body,
            from: msg.fromMe ? from : replyJid,
            rawFrom: from,
            to: resolvedTo,
            replyJid: replyJid,
            sender: msg.fromMe ? 'me' : 'contact',
            contactName: contactName,
            timestamp: new Date(msg.timestamp * 1000).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
        });

        // Only post webhook for incoming messages
        if (!msg.fromMe) {
            postWebhookLog({
                sessionId: sessionId,
                direction: 'IN',
                targetNumber: replyJid,  // use the proper JID for auto-reply targeting
                senderNumber: sessionData.phone,
                messageContent: body,
                status: 'RECEIVED',
                sourceLabel: `Incoming (${sessionId})`,
                errorReason: null
            }).catch(() => { });
        }
    });

    client.initialize().catch(err => {
        const errMsg = err?.message || String(err);
        console.error(`[SESSION-${sessionId}] Initialization error:`, errMsg);
        if (retryCount < 2) {
            console.log(`[SESSION-${sessionId}] Retrying initialization in 2s...`);
            try { client.destroy(); } catch {}
            setTimeout(() => initSession(sessionId, retryCount + 1), 2000);
        } else {
            sessionData.status = 'ERROR';
            sessionData.error = errMsg;
        }
    });

    return sessionData;
}

// --- REST API ENDPOINTS ---

app.get('/sessions', (req, res) => {
    const result = [];
    for (const [id, data] of sessions.entries()) {
        result.push({ sessionId: id, status: data.status, phone: data.phone, error: data.error || null });
    }
    res.json({ status: 'success', data: result });
});

app.post('/sessions/init', (req, res) => {
    const { sessionId } = req.body;
    if (!sessionId) return res.status(400).json({ status: 'error', message: 'sessionId is required' });

    if (sessions.has(sessionId)) {
        const existing = sessions.get(sessionId);
        if (existing.status !== 'ERROR' && existing.status !== 'DISCONNECTED') {
            return res.json({ status: 'success', message: 'Session already exists' });
        }
    }

    initSession(sessionId);
    res.json({ status: 'success', message: 'Session initialization started' });
});

app.get('/sessions/:id/status', (req, res) => {
    const sessionId = req.params.id;
    const sessionData = sessions.get(sessionId);
    if (!sessionData) return res.status(404).json({ status: 'error', message: 'Session not found' });

    res.json({
        status: 'success',
        sessionStatus: sessionData.status,
        qr: sessionData.qr,
        phone: sessionData.phone
    });
});

app.get('/history/:number', async (req, res) => {
    const { number } = req.params;
    const { sessionId } = req.query; // optional
    const formattedNumber = formatWhatsAppNumber(number);

    let targetSession = null;
    if (sessionId && sessions.has(sessionId)) {
        targetSession = sessions.get(sessionId);
    } else {
        for (const [id, data] of sessions.entries()) {
            if (data.status === 'READY') {
                targetSession = data;
                break;
            }
        }
    }

    if (!targetSession || targetSession.status !== 'READY') {
        return res.status(503).json({ status: 'error', message: 'No ready WhatsApp session available.' });
    }

    try {
        const chat = await targetSession.client.getChatById(formattedNumber);
        const messages = await chat.fetchMessages({ limit: 50 }); // fetch last 50 messages

        const formattedMessages = messages.map(msg => ({
            id: msg.id.id,
            text: msg.body,
            from: msg.from,
            to: msg.to,
            sender: msg.fromMe ? 'me' : 'contact',
            timestamp: new Date(msg.timestamp * 1000).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
            hasMedia: msg.hasMedia
        }));

        res.json({ status: 'success', data: formattedMessages });
    } catch (error) {
        res.status(500).json({ status: 'error', message: getErrorMessage(error) });
    }
});

app.post('/sessions/:id/sync-contacts', async (req, res) => {
    const sessionId = req.params.id;
    const sessionData = sessions.get(sessionId);
    if (!sessionData || sessionData.status !== 'READY' || !sessionData.client) {
        return res.status(400).json({ status: 'error', message: 'WhatsApp session belum READY.' });
    }
    const result = await syncContactsToBackend(sessionId, sessionData.client);
    res.json({ status: result.ok ? 'success' : 'error', ...result });
});

app.delete('/sessions/:id', async (req, res) => {
    const sessionId = req.params.id;
    const sessionData = sessions.get(sessionId);
    if (!sessionData) return res.status(404).json({ status: 'error', message: 'Session not found' });

    try {
        if (sessionData.client) {
            await sessionData.client.destroy();
        }

        const folderPath = path.join(__dirname, '.wwebjs_auth', `session-${sessionId}`);
        if (fs.existsSync(folderPath)) {
            fs.rmSync(folderPath, { recursive: true, force: true });
        }

        sessions.delete(sessionId);
        res.json({ status: 'success', message: 'Session removed' });
    } catch (e) {
        res.status(500).json({ status: 'error', message: getErrorMessage(e) });
    }
});

app.post('/send', async (req, res) => {
    console.log('[DEBUG /send] Body received:', req.body);
    const { sessionId, number, message, sourceLabel } = req.body;
    if (!number || !message) {
        return res.status(400).json({ status: 'error', message: 'number and message are required' });
    }

    let targetSession = null;
    let targetSessionId = sessionId;

    if (sessionId && sessions.has(sessionId)) {
        targetSession = sessions.get(sessionId);
    } else {
        // Fallback to first READY session if sessionId not provided or invalid
        for (const [id, data] of sessions.entries()) {
            if (data.status === 'READY') {
                targetSession = data;
                targetSessionId = id;
                break;
            }
        }
    }

    if (!targetSession || targetSession.status !== 'READY') {
        return res.status(503).json({ status: 'error', message: 'No ready WhatsApp session available.' });
    }

    const formattedNumber = formatWhatsAppNumber(number);
    console.log(`[SEND-${targetSessionId}] To: ${formattedNumber} | Message: ${message}`);

    try {
        let sentMsg = null;
        if (formattedNumber.includes('@lid') && recentLidMessages.has(formattedNumber)) {
            console.log(`[SEND-${targetSessionId}] Target is LID, using cached msg.reply()`);
            const cachedMsg = recentLidMessages.get(formattedNumber);
            sentMsg = await cachedMsg.reply(message);
        } else {
            const numberId = await targetSession.client.getNumberId(formattedNumber);
            const targetJid = numberId ? numberId._serialized : formattedNumber;

            if (!numberId) {
                console.warn(`[SEND-${targetSessionId}] WARNING: Number ${formattedNumber} is not registered on WhatsApp!`);
            }
            await simulateHumanTyping(targetSession.client, targetJid);
            sentMsg = await targetSession.client.sendMessage(targetJid, message);
        }
        postWebhookLog({
            sessionId: targetSessionId,
            direction: 'OUT',
            targetNumber: formattedNumber,
            senderNumber: targetSession.phone,
            messageContent: message,
            status: 'SENT',
            sourceLabel: sourceLabel || `Manual Chat (${targetSessionId})`,
            errorReason: null
        }).catch(() => { });

        // Note: client.on('message_create') already emits the sent message with sentMsg.id.id.
        // Emit with the exact same WhatsApp message ID so frontend deduplicates cleanly.
        if (sentMsg?.id?.id) {
            io.emit('message', {
                sessionId: targetSessionId,
                id: sentMsg.id.id,
                text: message,
                from: targetSession.phone + '@c.us',
                to: formattedNumber,
                sender: 'me',
                timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
            });
        }

        res.json({ status: 'success', message: 'Message sent', to: formattedNumber });
    } catch (error) {
        const errMsg = getErrorMessage(error);
        console.error(`[SEND-${targetSessionId}] Error:`, errMsg);

        postWebhookLog({
            sessionId: targetSessionId,
            direction: 'OUT',
            targetNumber: formattedNumber,
            senderNumber: targetSession.phone,
            messageContent: message,
            status: 'FAILED',
            sourceLabel: sourceLabel || `Manual Chat (${targetSessionId})`,
            errorReason: errMsg
        }).catch(() => { });

        res.status(500).json({ status: 'error', message: 'Failed to send message', error: errMsg });
        if (isDetachedFrameError(errMsg)) {
            recoverSession(targetSessionId);
        }
    }
});

app.post('/send-media', async (req, res) => {
    const { sessionId, number, base64, mimetype, filename, caption, sourceLabel } = req.body;
    if (!number || !base64 || !mimetype) {
        return res.status(400).json({ status: 'error', message: 'number, base64, and mimetype are required' });
    }

    let targetSession = null;
    let targetSessionId = sessionId;

    if (sessionId && sessions.has(sessionId)) {
        targetSession = sessions.get(sessionId);
    } else {
        for (const [id, data] of sessions.entries()) {
            if (data.status === 'READY') {
                targetSession = data;
                targetSessionId = id;
                break;
            }
        }
    }

    if (!targetSession || targetSession.status !== 'READY') {
        return res.status(503).json({ status: 'error', message: 'No ready WhatsApp session available.' });
    }

    const formattedNumber = formatWhatsAppNumber(number);
    console.log(`[SEND-MEDIA-${targetSessionId}] To: ${formattedNumber}`);

    try {
        const media = new MessageMedia(mimetype, base64, filename || 'file');
        await simulateHumanTyping(targetSession.client, formattedNumber);
        await targetSession.client.sendMessage(formattedNumber, media, { caption: caption || '' });

        postWebhookLog({
            sessionId: targetSessionId,
            direction: 'OUT',
            targetNumber: formattedNumber,
            senderNumber: targetSession.phone,
            messageContent: `[Media: ${filename || mimetype}] ${caption || ''}`.trim(),
            status: 'SENT',
            sourceLabel: sourceLabel || `Manual Chat (${targetSessionId})`,
            errorReason: null
        }).catch(() => { });

        res.json({ status: 'success', message: 'Media sent', to: formattedNumber });
    } catch (error) {
        const errMsg = getErrorMessage(error);
        console.error(`[SEND-MEDIA-${targetSessionId}] Error:`, errMsg);

        postWebhookLog({
            sessionId: targetSessionId,
            direction: 'OUT',
            targetNumber: formattedNumber,
            senderNumber: targetSession.phone,
            messageContent: `[Media: ${filename || mimetype}]`,
            status: 'FAILED',
            sourceLabel: sourceLabel || `Manual Chat (${targetSessionId})`,
            errorReason: errMsg
        }).catch(() => { });

        res.status(500).json({ status: 'error', message: 'Failed to send media', error: errMsg });
        if (isDetachedFrameError(errMsg)) {
            recoverSession(targetSessionId);
        }
    }
});

server.listen(port, () => {
    console.log(`\nWhatsApp Multi-Device Engine is running on http://localhost:${port}`);
    console.log(`Backend webhook URL: ${BACKEND_URL}`);

    // Auto-restore existing sessions
    const authDir = path.join(__dirname, '.wwebjs_auth');
    if (fs.existsSync(authDir)) {
        const dirs = fs.readdirSync(authDir);
        dirs.forEach(dir => {
            if (dir.startsWith('session-')) {
                const sessionId = dir.substring(8);
                console.log(`[AUTO-RESTORE] Restoring existing session: ${sessionId}`);
                initSession(sessionId);
            }
        });
    }
});
