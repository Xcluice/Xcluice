// Xcluice Play Custom Backend Server (Vercel Serverless Node.js API)
// Dedicated Mumbai (ap-south-1) Postgres + Storage backend (isolated from Xcluice main DB)

const SB_URL = 'https://xcbqhpuvcjdmchbkrjsd.supabase.co';
const SB_KEY = 'sb_publishable_DDJhH8vB4roYrjrOxiigNQ_yfdqPhB4';
const BUCKET = 'play-assets';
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

function normalizeEmail(input) {
  const s = String(input || '').trim().toLowerCase();
  if (!s) return '';
  if (s.includes('@')) return s;
  const h = cleanHandle(s);
  return h ? `${h}@${AUTH_DOMAIN}` : '';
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
    prefix: `uploads/${userId}`
  };
}

function restHeaders(token, extra = {}) {
  const h = {
    apikey: SB_KEY,
    'Content-Type': 'application/json',
    ...extra
  };
  if (token) h.Authorization = `Bearer ${token}`;
  return h;
}

async function verifyUser(token) {
  if (!token) return null;
  const r = await fetch(`${SB_URL}/auth/v1/user`, {
    headers: { apikey: SB_KEY, Authorization: `Bearer ${token}` }
  });
  if (!r.ok) return null;
  return r.json();
}

function extractStoragePath(url) {
  const prefix = `${SB_URL}/storage/v1/object/public/${BUCKET}/`;
  const s = String(url || '').trim();
  if (!s.startsWith(prefix)) return '';
  try {
    return decodeURIComponent(s.slice(prefix.length).split('?')[0]);
  } catch {
    return s.slice(prefix.length).split('?')[0];
  }
}

async function deleteStoragePaths(token, paths) {
  const unique = [...new Set(paths.filter(Boolean))];
  if (!unique.length) return 0;
  let deleted = 0;
  for (const p of unique) {
    const encoded = p.split('/').map(encodeURIComponent).join('/');
    const r = await fetch(`${SB_URL}/storage/v1/object/${BUCKET}/${encoded}`, {
      method: 'DELETE',
      headers: { apikey: SB_KEY, Authorization: `Bearer ${token}` }
    }).catch(() => null);
    if (r && r.ok) deleted++;
  }
  return deleted;
}

function slugify(str) {
  return String(str || '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 40) || `app_${Date.now()}`;
}

function mapAppRow(r) {
  return {
    id: r.id,
    ownerId: r.owner_id,
    name: r.name,
    developer: r.developer,
    developerLogoUrl: r.developer_logo_url || '',
    packageName: r.package_name || '',
    versionTag: r.version_tag || 'v1.0.0',
    tab: r.tab === 'games' ? 'games' : 'apps',
    category: r.category || 'Tools',
    summary: r.summary || '',
    whatsNew: r.whats_new || '',
    tags: Array.isArray(r.tags) ? r.tags : [],
    iconUrl: r.icon_url || '',
    screenshotUrls: Array.isArray(r.screenshot_urls) ? r.screenshot_urls : [],
    apkDownloadUrl: r.apk_download_url || '',
    apkSizeBytes: Number(r.apk_size_bytes || 0),
    repoOwner: r.repo_owner || '',
    repoName: r.repo_name || '',
    releasePageUrl: r.release_page_url || '',
    publishedAt: r.published_at || '',
    updatedAt: r.updated_at || ''
  };
}

module.exports = async (req, res) => {
  if (req.method === 'OPTIONS') {
    return sendJson(res, 204, {});
  }

  const urlObj = new URL(req.url || '/api/play', 'https://xcluice.vercel.app');
  const action = (urlObj.searchParams.get('action') || 'catalog').toLowerCase();

  try {
    // 1. Public live catalog from Postgres (fast!)
    if (action === 'catalog' && req.method === 'GET') {
      const r = await fetch(`${SB_URL}/rest/v1/play_apps?select=*&order=updated_at.desc`, {
        headers: { apikey: SB_KEY }
      });
      const rows = r.ok ? await r.json() : [];
      const apps = Array.isArray(rows) ? rows.map(mapAppRow) : [];
      return sendJson(res, 200, { ok: true, count: apps.length, apps });
    }

    // 2. Register a new Developer Account
    if (action === 'register' && req.method === 'POST') {
      const body = await readBody(req);
      const rawInput = String(body.email || body.username || '').trim();
      const email = normalizeEmail(rawInput);
      const password = String(body.password || '');
      const companyName = String(body.companyName || '').trim();
      const logoUrl = String(body.logoUrl || '').trim();
      const displayHandle = rawInput.includes('@') ? rawInput.split('@')[0] : cleanHandle(rawInput);

      if (!email || password.length < 6 || !companyName) {
        return sendJson(res, 400, {
          ok: false,
          error: 'Username/email, password (6+ chars), and company name are required.'
        });
      }

      const signUpRes = await fetch(`${SB_URL}/auth/v1/signup`, {
        method: 'POST',
        headers: { apikey: SB_KEY, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          email,
          password,
          data: { handle: displayHandle, company_name: companyName }
        })
      });
      const signUpData = await signUpRes.json().catch(() => ({}));
      if (!signUpRes.ok || !signUpData.user) {
        const msg = signUpData.msg || signUpData.error_description || signUpData.message || 'Could not create developer account.';
        return sendJson(res, 400, { ok: false, error: msg });
      }
      if (!signUpData.access_token) {
        return sendJson(res, 400, {
          ok: false,
          error: 'Email confirmation is enabled on this backend project; please try again once disabled.'
        });
      }

      const token = signUpData.access_token;
      const userId = signUpData.user.id;
      const devRow = {
        id: userId,
        username: displayHandle,
        email,
        company_name: companyName,
        logo_url: logoUrl
      };

      const ins = await fetch(`${SB_URL}/rest/v1/play_developers`, {
        method: 'POST',
        headers: restHeaders(token, { Prefer: 'resolution=merge-duplicates,return=minimal' }),
        body: JSON.stringify(devRow)
      });
      if (!ins.ok) {
        const errText = await ins.text().catch(() => '');
        return sendJson(res, 500, { ok: false, error: `Could not save developer profile: ${errText}` });
      }

      return sendJson(res, 200, {
        ok: true,
        token,
        refreshToken: signUpData.refresh_token || '',
        developer: {
          userId,
          username: displayHandle,
          email,
          companyName,
          logoUrl
        },
        uploadTarget: buildUploadTarget(userId)
      });
    }

    // 3. Sign in to an existing Developer Account
    if (action === 'login' && req.method === 'POST') {
      const body = await readBody(req);
      const rawInput = String(body.email || body.username || '').trim();
      const email = normalizeEmail(rawInput);
      const password = String(body.password || '');
      if (!email || !password) {
        return sendJson(res, 400, { ok: false, error: 'Username/email and password are required.' });
      }

      const loginRes = await fetch(`${SB_URL}/auth/v1/token?grant_type=password`, {
        method: 'POST',
        headers: { apikey: SB_KEY, 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password })
      });
      const loginData = await loginRes.json().catch(() => ({}));
      if (!loginRes.ok || !loginData.access_token || !loginData.user) {
        const msg = loginData.error_description || loginData.msg || 'Invalid login credentials.';
        return sendJson(res, 401, { ok: false, error: msg });
      }

      const token = loginData.access_token;
      const userId = loginData.user.id;
      const profRes = await fetch(`${SB_URL}/rest/v1/play_developers?id=eq.${userId}&select=*`, {
        headers: restHeaders(token)
      });
      const profRows = profRes.ok ? await profRes.json() : [];
      const row = Array.isArray(profRows) && profRows.length > 0 ? profRows[0] : null;
      const meta = loginData.user.user_metadata || {};

      const developer = row ? {
        userId: row.id,
        username: row.username,
        email: row.email,
        companyName: row.company_name,
        logoUrl: row.logo_url || ''
      } : {
        userId,
        username: meta.handle || rawInput.split('@')[0],
        email,
        companyName: meta.company_name || (meta.handle || rawInput.split('@')[0]),
        logoUrl: ''
      };

      return sendJson(res, 200, {
        ok: true,
        token,
        refreshToken: loginData.refresh_token || '',
        developer,
        uploadTarget: buildUploadTarget(userId)
      });
    }

    // 3b. Silent Token Refresh (keeps developer signed in indefinitely!)
    if (action === 'refresh' && req.method === 'POST') {
      const body = await readBody(req);
      const refreshToken = String(body.refreshToken || body.refresh_token || '').trim();
      if (!refreshToken) {
        return sendJson(res, 400, { ok: false, error: 'Refresh token is required.' });
      }

      const refRes = await fetch(`${SB_URL}/auth/v1/token?grant_type=refresh_token`, {
        method: 'POST',
        headers: { apikey: SB_KEY, 'Content-Type': 'application/json' },
        body: JSON.stringify({ refresh_token: refreshToken })
      });
      const refData = await refRes.json().catch(() => ({}));
      if (!refRes.ok || !refData.access_token || !refData.user) {
        const msg = refData.error_description || refData.msg || 'Could not refresh session.';
        return sendJson(res, 401, { ok: false, error: msg });
      }

      const userId = refData.user.id;
      return sendJson(res, 200, {
        ok: true,
        token: refData.access_token,
        refreshToken: refData.refresh_token || refreshToken,
        userId,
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

    // 5. Update Developer Profile (Company Name + Company Logo) & clean replaced logo
    if (action === 'profile' && req.method === 'POST') {
      const body = await readBody(req);
      const companyName = String(body.companyName || '').trim();
      const logoUrl = String(body.logoUrl || '').trim();
      if (!companyName) {
        return sendJson(res, 400, { ok: false, error: 'Company name cannot be empty.' });
      }

      const oldProfRes = await fetch(`${SB_URL}/rest/v1/play_developers?id=eq.${userId}&select=logo_url`, {
        headers: restHeaders(token)
      }).catch(() => null);
      const oldProfRows = oldProfRes && oldProfRes.ok ? await oldProfRes.json().catch(() => []) : [];
      const oldLogoUrl = Array.isArray(oldProfRows) && oldProfRows.length > 0 ? (oldProfRows[0].logo_url || '') : '';

      const up = await fetch(`${SB_URL}/rest/v1/play_developers?id=eq.${userId}`, {
        method: 'PATCH',
        headers: restHeaders(token, { Prefer: 'return=representation' }),
        body: JSON.stringify({
          company_name: companyName,
          logo_url: logoUrl,
          updated_at: new Date().toISOString()
        })
      });
      if (!up.ok) {
        const errText = await up.text().catch(() => '');
        return sendJson(res, 500, { ok: false, error: `Profile update failed: ${errText}` });
      }

      if (oldLogoUrl && oldLogoUrl !== logoUrl) {
        const oldLogoPath = extractStoragePath(oldLogoUrl);
        if (oldLogoPath) await deleteStoragePaths(token, [oldLogoPath]);
      }

      // Sync developer name & logo across their published apps
      await fetch(`${SB_URL}/rest/v1/play_apps?owner_id=eq.${userId}`, {
        method: 'PATCH',
        headers: restHeaders(token, { Prefer: 'return=minimal' }),
        body: JSON.stringify({
          developer: companyName,
          developer_logo_url: logoUrl
        })
      }).catch(() => {});

      const meta = user.user_metadata || {};
      return sendJson(res, 200, {
        ok: true,
        developer: {
          userId,
          username: meta.handle || (user.email || '').split('@')[0],
          email: user.email || '',
          companyName,
          logoUrl
        }
      });
    }

    // 6. Publish or Update an App (auto-deletes old replaced APK/icon/screenshots from storage!)
    if (action === 'publish' && req.method === 'POST') {
      const body = await readBody(req);
      const profRes = await fetch(`${SB_URL}/rest/v1/play_developers?id=eq.${userId}&select=*`, {
        headers: restHeaders(token)
      });
      const profRows = profRes.ok ? await profRes.json() : [];
      const devRow = Array.isArray(profRows) && profRows.length > 0 ? profRows[0] : null;
      const devCompany = devRow?.company_name || (user.email || 'Developer').split('@')[0];
      const devLogo = devRow?.logo_url || '';

      const name = String(body.name || '').trim();
      const packageName = String(body.packageName || '').trim();
      const versionName = String(body.versionName || 'v1.0.0').trim() || 'v1.0.0';
      const tab = body.tab === 'games' ? 'games' : 'apps';
      const category = String(body.category || (tab === 'games' ? 'Action' : 'Tools')).trim();
      const summary = String(body.summary || '').trim() || `Published by ${devCompany} on Xcluice Play.`;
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

      const requestedId = String(body.id || '').trim();
      const appId = requestedId || `dev_${slugify(name)}_${Date.now().toString(36)}`;

      let oldRow = null;
      if (requestedId) {
        const oldRes = await fetch(
          `${SB_URL}/rest/v1/play_apps?id=eq.${encodeURIComponent(requestedId)}&owner_id=eq.${userId}&select=apk_download_url,icon_url,screenshot_urls`,
          { headers: restHeaders(token) }
        ).catch(() => null);
        const oldRows = oldRes && oldRes.ok ? await oldRes.json().catch(() => []) : [];
        if (Array.isArray(oldRows) && oldRows.length > 0) {
          oldRow = oldRows[0];
        }
      }

      const rowPayload = {
        id: appId,
        owner_id: userId,
        name,
        developer: devCompany,
        developer_logo_url: devLogo,
        package_name: packageName || `com.xcluice.community.${slugify(name)}`,
        version_tag: versionName,
        tab,
        category,
        summary,
        whats_new: whatsNew,
        tags: Array.isArray(body.tags) && body.tags.length > 0
          ? body.tags.map((t) => String(t).trim()).filter(Boolean).slice(0, 4)
          : [category, devCompany],
        icon_url: iconUrl,
        screenshot_urls: screenshotUrls,
        apk_download_url: apkUrl,
        apk_size_bytes: apkSizeBytes,
        repo_owner: repoOwner,
        repo_name: repoName,
        release_page_url: releasePageUrl,
        published_at: new Date().toISOString().slice(0, 10),
        updated_at: new Date().toISOString()
      };

      const ins = await fetch(`${SB_URL}/rest/v1/play_apps`, {
        method: 'POST',
        headers: restHeaders(token, { Prefer: 'resolution=merge-duplicates,return=representation' }),
        body: JSON.stringify(rowPayload)
      });
      if (!ins.ok) {
        const errText = await ins.text().catch(() => '');
        return sendJson(res, 500, { ok: false, error: `Publish failed: ${errText}` });
      }
      const saved = await ins.json().catch(() => [rowPayload]);

      let cleanedOldFiles = 0;
      if (oldRow) {
        const stalePaths = [];
        if (oldRow.apk_download_url && oldRow.apk_download_url !== apkUrl) {
          stalePaths.push(extractStoragePath(oldRow.apk_download_url));
        }
        if (oldRow.icon_url && oldRow.icon_url !== iconUrl) {
          stalePaths.push(extractStoragePath(oldRow.icon_url));
        }
        const oldShots = Array.isArray(oldRow.screenshot_urls) ? oldRow.screenshot_urls : [];
        for (const s of oldShots) {
          if (s && !screenshotUrls.includes(s)) {
            stalePaths.push(extractStoragePath(s));
          }
        }
        cleanedOldFiles = await deleteStoragePaths(token, stalePaths);
      }

      return sendJson(res, 200, {
        ok: true,
        cleanedOldFiles,
        app: mapAppRow(Array.isArray(saved) ? saved[0] : saved)
      });
    }

    // 7. Delete an App owned by this Developer (and delete all its stored APK/icon/screenshots!)
    if (action === 'delete' && req.method === 'POST') {
      const body = await readBody(req);
      const id = String(body.id || '').trim();
      if (!id) return sendJson(res, 400, { ok: false, error: 'App id is required.' });

      const oldRes = await fetch(
        `${SB_URL}/rest/v1/play_apps?id=eq.${encodeURIComponent(id)}&owner_id=eq.${userId}&select=apk_download_url,icon_url,screenshot_urls`,
        { headers: restHeaders(token) }
      ).catch(() => null);
      const oldRows = oldRes && oldRes.ok ? await oldRes.json().catch(() => []) : [];
      const oldRow = Array.isArray(oldRows) && oldRows.length > 0 ? oldRows[0] : null;

      const del = await fetch(`${SB_URL}/rest/v1/play_apps?id=eq.${encodeURIComponent(id)}&owner_id=eq.${userId}`, {
        method: 'DELETE',
        headers: restHeaders(token, { Prefer: 'return=minimal' })
      });
      if (!del.ok) {
        const errText = await del.text().catch(() => '');
        return sendJson(res, 500, { ok: false, error: `Delete failed: ${errText}` });
      }

      let cleanedOldFiles = 0;
      if (oldRow) {
        const paths = [
          extractStoragePath(oldRow.apk_download_url),
          extractStoragePath(oldRow.icon_url),
          ...(Array.isArray(oldRow.screenshot_urls) ? oldRow.screenshot_urls.map(extractStoragePath) : [])
        ];
        cleanedOldFiles = await deleteStoragePaths(token, paths);
      }

      return sendJson(res, 200, { ok: true, deletedId: id, cleanedOldFiles });
    }

    return sendJson(res, 400, { ok: false, error: `Unknown action: ${action}` });
  } catch (err) {
    return sendJson(res, 500, { ok: false, error: err?.message || 'Internal server error' });
  }
};
