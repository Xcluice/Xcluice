// Xcluice Play Custom Backend Server (Vercel Serverless Node.js API)
// Isolated developer namespace so signups never collide with fosthub_users_username_key

const SB_URL = 'https://wwtuuhugmgvopmlrgery.supabase.co';
const SB_KEY = 'sb_publishable_iJjSbOidy7ysX7wQ6pij6Q_fK3YHyGN';
const BUCKET = 'homework-files';
const PREFIX = 'xcluice-play';
const CATALOG_PATH = `${PREFIX}/catalog.json`;
const AUTH_DOMAIN = 'mailinator.com';

function sendJson(res, status, data) {
  res.statusCode = status;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
  res.setHeader('Cache-Control', 'no-store');
  res.end(JSON.stringify(data));
}

async function readBody(req) {
  if (req.body && typeof req.body === 'object') return req.body;
  if (typeof req.body === 'string') {
    try { return JSON.parse(req.body); } catch { return {}; }
  }
  return new Promise((resolve) => {
    let raw = '';
    req.on('data', (chunk) => { raw += chunk; });
    req.on('end', () => {
      try { resolve(raw ? JSON.parse(raw) : {}); } catch { resolve({}); }
    });
    req.on('error', () => resolve({}));
  });
}

function cleanHandle(input) {
  return String(input || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9._-]/g, '');
}

function devEmailCandidates(input) {
  const s = String(input || '').trim().toLowerCase();
  if (!s) return [];
  if (s.includes('@')) return [s];
  const h = cleanHandle(s);
  if (!h) return [];
  return [`playdev.${h}@${AUTH_DOMAIN}`, `${h}@${AUTH_DOMAIN}`];
}

function getBearerToken(req) {
  const auth = req.headers.authorization || req.headers.Authorization || '';
  const m = /^Bearer\s+(.+)$/i.exec(String(auth).trim());
  return m ? m[1].trim() : '';
}

function buildUploadTarget(userId) {
  return {
    uploadBaseUrl: `${SB_URL}/storage/v1/object/${BUCKET}`,
    publicBaseUrl: `${SB_URL}/storage/v1/object/public/${BUCKET}`,
    apiKey: SB_KEY,
    prefix: `${PREFIX}/uploads/${userId}`
  };
}

async function verifyUser(token) {
  if (!token) return null;
  const r = await fetch(`${SB_URL}/auth/v1/user`, {
    headers: { apikey: SB_KEY, Authorization: `Bearer ${token}` }
  });
  if (!r.ok) return null;
  return r.json();
}

async function readPublicJson(path, fallback) {
  try {
    const url = `${SB_URL}/storage/v1/object/public/${BUCKET}/${path}?t=${Date.now()}`;
    const r = await fetch(url, { headers: { 'Cache-Control': 'no-cache' } });
    if (!r.ok) return fallback;
    return await r.json();
  } catch {
    return fallback;
  }
}

async function writeStorageJson(path, token, obj) {
  const payload = JSON.stringify(obj);
  const r = await fetch(`${SB_URL}/storage/v1/object/${BUCKET}/${path}`, {
    method: 'POST',
    headers: {
      apikey: SB_KEY,
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      'x-upsert': 'true'
    },
    body: payload
  });
  if (!r.ok) {
    const errText = await r.text().catch(() => '');
    throw new Error(`Storage write failed (${r.status}): ${errText}`);
  }
  return `${SB_URL}/storage/v1/object/public/${BUCKET}/${path}`;
}

function slugify(str) {
  return String(str || '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 40) || `app_${Date.now()}`;
}

module.exports = async (req, res) => {
  if (req.method === 'OPTIONS') {
    return sendJson(res, 204, {});
  }

  const urlObj = new URL(req.url || '/api/play', 'https://xcluice.vercel.app');
  const action = (urlObj.searchParams.get('action') || 'catalog').toLowerCase();

  try {
    // 1. Public live catalog of all developer-published apps
    if (action === 'catalog' && req.method === 'GET') {
      const catalog = await readPublicJson(CATALOG_PATH, { apps: [] });
      const apps = Array.isArray(catalog.apps) ? catalog.apps : [];
      return sendJson(res, 200, { ok: true, count: apps.length, apps });
    }

    // 2. Register a new Developer Account
    if (action === 'register' && req.method === 'POST') {
      const body = await readBody(req);
      const rawInput = String(body.email || body.username || '').trim();
      const password = String(body.password || '');
      const companyName = String(body.companyName || '').trim();
      const logoUrl = String(body.logoUrl || '').trim();

      const candidates = devEmailCandidates(rawInput);
      const email = candidates[0] || '';
      const displayHandle = rawInput.includes('@') ? rawInput.split('@')[0] : cleanHandle(rawInput);

      if (!email || password.length < 6 || !companyName) {
        return sendJson(res, 400, {
          ok: false,
          error: 'Username/email, password (6+ chars), and company name are required.'
        });
      }

      // Unique internal username avoids any collision with fosthub_users_username_key trigger
      const uniqueTriggerUsername = `playdev_${slugify(displayHandle).slice(0, 18)}_${Date.now().toString(36)}`;

      const signUpRes = await fetch(`${SB_URL}/auth/v1/signup`, {
        method: 'POST',
        headers: { apikey: SB_KEY, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          email,
          password,
          data: {
            username: uniqueTriggerUsername,
            display_name: companyName,
            company_name: companyName,
            logo_url: logoUrl,
            handle: displayHandle
          }
        })
      });
      const signUpData = await signUpRes.json().catch(() => ({}));
      if (!signUpRes.ok || !signUpData.access_token || !signUpData.user) {
        const msg = signUpData.msg || signUpData.error_description || signUpData.message || 'Could not create developer account.';
        return sendJson(res, 400, { ok: false, error: msg });
      }

      const token = signUpData.access_token;
      const userId = signUpData.user.id;
      const profile = {
        userId,
        username: displayHandle,
        email,
        companyName,
        logoUrl,
        createdAt: new Date().toISOString()
      };
      await writeStorageJson(`${PREFIX}/devs/${userId}.json`, token, profile).catch(() => {});

      return sendJson(res, 200, {
        ok: true,
        token,
        refreshToken: signUpData.refresh_token || '',
        developer: profile,
        uploadTarget: buildUploadTarget(userId)
      });
    }

    // 3. Sign in to an existing Developer Account (supports both new playdev accounts & existing Xcluice accounts)
    if (action === 'login' && req.method === 'POST') {
      const body = await readBody(req);
      const rawInput = String(body.email || body.username || '').trim();
      const password = String(body.password || '');
      const candidates = devEmailCandidates(rawInput);

      if (candidates.length === 0 || !password) {
        return sendJson(res, 400, { ok: false, error: 'Username/email and password are required.' });
      }

      let loginData = null;
      let matchedEmail = '';
      let lastError = 'Invalid login credentials.';

      for (const email of candidates) {
        const loginRes = await fetch(`${SB_URL}/auth/v1/token?grant_type=password`, {
          method: 'POST',
          headers: { apikey: SB_KEY, 'Content-Type': 'application/json' },
          body: JSON.stringify({ email, password })
        });
        const data = await loginRes.json().catch(() => ({}));
        if (loginRes.ok && data.access_token && data.user) {
          loginData = data;
          matchedEmail = email;
          break;
        }
        lastError = data.error_description || data.msg || lastError;
      }

      if (!loginData) {
        return sendJson(res, 401, { ok: false, error: lastError });
      }

      const token = loginData.access_token;
      const userId = loginData.user.id;
      let profile = await readPublicJson(`${PREFIX}/devs/${userId}.json`, null);
      if (!profile) {
        const meta = loginData.user.user_metadata || {};
        profile = {
          userId,
          username: meta.handle || rawInput.split('@')[0],
          email: matchedEmail,
          companyName: meta.company_name || meta.display_name || (meta.handle || rawInput.split('@')[0]),
          logoUrl: meta.logo_url || '',
          createdAt: new Date().toISOString()
        };
        await writeStorageJson(`${PREFIX}/devs/${userId}.json`, token, profile).catch(() => {});
      }

      return sendJson(res, 200, {
        ok: true,
        token,
        refreshToken: loginData.refresh_token || '',
        developer: profile,
        uploadTarget: buildUploadTarget(userId)
      });
    }

    // Authenticated endpoints below
    const token = getBearerToken(req);
    const user = await verifyUser(token);
    if (!user || !user.id) {
      return sendJson(res, 401, { ok: false, error: 'Session expired. Please sign in again.' });
    }
    const userId = user.id;

    // 4. Direct binary upload target
    if (action === 'upload_target' && req.method === 'GET') {
      return sendJson(res, 200, {
        ok: true,
        ...buildUploadTarget(userId)
      });
    }

    // 5. Update Developer Profile (Company Name + Company Logo)
    if (action === 'profile' && req.method === 'POST') {
      const body = await readBody(req);
      const meta = user.user_metadata || {};
      const existing = await readPublicJson(`${PREFIX}/devs/${userId}.json`, {
        userId,
        username: meta.handle || (user.email || '').split('@')[0],
        email: user.email || '',
        companyName: meta.company_name || '',
        logoUrl: meta.logo_url || '',
        createdAt: new Date().toISOString()
      });

      const companyName = String(body.companyName ?? existing.companyName ?? '').trim();
      const logoUrl = String(body.logoUrl ?? existing.logoUrl ?? '').trim();
      if (!companyName) {
        return sendJson(res, 400, { ok: false, error: 'Company name cannot be empty.' });
      }

      const updated = {
        ...existing,
        companyName,
        logoUrl,
        updatedAt: new Date().toISOString()
      };
      await writeStorageJson(`${PREFIX}/devs/${userId}.json`, token, updated);

      const catalog = await readPublicJson(CATALOG_PATH, { apps: [] });
      if (Array.isArray(catalog.apps) && catalog.apps.length > 0) {
        let changed = false;
        catalog.apps = catalog.apps.map((app) => {
          if (app.ownerId === userId) {
            changed = true;
            return { ...app, developer: companyName, developerLogoUrl: logoUrl };
          }
          return app;
        });
        if (changed) {
          await writeStorageJson(CATALOG_PATH, token, catalog).catch(() => {});
        }
      }

      return sendJson(res, 200, { ok: true, developer: updated });
    }

    // 6. Publish or Update an App
    if (action === 'publish' && req.method === 'POST') {
      const body = await readBody(req);
      const meta = user.user_metadata || {};
      const profile = await readPublicJson(`${PREFIX}/devs/${userId}.json`, {
        userId,
        companyName: meta.company_name || meta.display_name || (user.email || 'Developer').split('@')[0],
        logoUrl: meta.logo_url || ''
      });

      const name = String(body.name || '').trim();
      const packageName = String(body.packageName || '').trim();
      const versionName = String(body.versionName || 'v1.0.0').trim() || 'v1.0.0';
      const tab = body.tab === 'games' ? 'games' : 'apps';
      const category = String(body.category || (tab === 'games' ? 'Action' : 'Tools')).trim();
      const summary = String(body.summary || '').trim() || `Published by ${profile.companyName} on Xcluice Play.`;
      const whatsNew = String(body.whatsNew || '').trim() || `Release ${versionName} published on Xcluice Play.`;
      const iconUrl = String(body.iconUrl || '').trim();
      const screenshotUrls = Array.isArray(body.screenshotUrls)
        ? body.screenshotUrls.map((u) => String(u || '').trim()).filter(Boolean).slice(0, 6)
        : [];
      const apkUrl = String(body.apkUrl || '').trim();
      const apkSizeBytes = Number(body.apkSizeBytes || 0) || 0;
      const repoOwner = String(body.repoOwner || '').trim();
      const repoName = String(body.repoName || '').trim();
      const releasePageUrl = String(body.releasePageUrl || '').trim()
        || (repoOwner && repoName ? `https://github.com/${repoOwner}/${repoName}/releases/latest` : apkUrl);

      if (!name) {
        return sendJson(res, 400, { ok: false, error: 'App name is required.' });
      }
      if (!apkUrl && !(repoOwner && repoName)) {
        return sendJson(res, 400, { ok: false, error: 'Provide either an uploaded APK, a direct APK URL, or a GitHub repo.' });
      }

      const catalog = await readPublicJson(CATALOG_PATH, { apps: [] });
      const apps = Array.isArray(catalog.apps) ? catalog.apps : [];

      const requestedId = String(body.id || '').trim();
      const appId = requestedId || `dev_${slugify(name)}_${Date.now().toString(36)}`;
      const existingIdx = apps.findIndex((a) => a.id === appId);
      if (existingIdx >= 0 && apps[existingIdx].ownerId !== userId) {
        return sendJson(res, 403, { ok: false, error: 'You do not own this app listing.' });
      }

      const entry = {
        id: appId,
        ownerId: userId,
        name,
        developer: profile.companyName || 'Indie Developer',
        developerLogoUrl: profile.logoUrl || '',
        packageName: packageName || `com.xcluice.community.${slugify(name)}`,
        versionTag: versionName,
        tab,
        category,
        summary,
        whatsNew,
        tags: Array.isArray(body.tags) && body.tags.length > 0
          ? body.tags.map((t) => String(t).trim()).filter(Boolean).slice(0, 4)
          : [category, profile.companyName || 'Community'],
        iconUrl,
        screenshotUrls,
        apkDownloadUrl: apkUrl,
        apkSizeBytes,
        repoOwner,
        repoName,
        releasePageUrl,
        publishedAt: new Date().toISOString().slice(0, 10),
        updatedAt: new Date().toISOString()
      };

      if (existingIdx >= 0) {
        apps[existingIdx] = entry;
      } else {
        apps.unshift(entry);
      }

      await writeStorageJson(CATALOG_PATH, token, { apps });
      return sendJson(res, 200, { ok: true, app: entry });
    }

    // 7. Delete an App owned by this Developer
    if (action === 'delete' && req.method === 'POST') {
      const body = await readBody(req);
      const id = String(body.id || '').trim();
      if (!id) return sendJson(res, 400, { ok: false, error: 'App id is required.' });

      const catalog = await readPublicJson(CATALOG_PATH, { apps: [] });
      const apps = Array.isArray(catalog.apps) ? catalog.apps : [];
      const target = apps.find((a) => a.id === id);
      if (!target) return sendJson(res, 404, { ok: false, error: 'App not found.' });
      if (target.ownerId !== userId) {
        return sendJson(res, 403, { ok: false, error: 'You can only remove your own apps.' });
      }

      const nextApps = apps.filter((a) => a.id !== id);
      await writeStorageJson(CATALOG_PATH, token, { apps: nextApps });
      return sendJson(res, 200, { ok: true, deletedId: id });
    }

    return sendJson(res, 400, { ok: false, error: `Unknown action: ${action}` });
  } catch (err) {
    return sendJson(res, 500, { ok: false, error: err?.message || 'Internal server error' });
  }
};
