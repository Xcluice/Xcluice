// Vercel Serverless API for Xcluice Play Studio (Cloud Android APK Builder)
// Requires env var: GITHUB_TOKEN (GitHub PAT with repo + workflow scopes)

const SB_URL = process.env.SUPABASE_URL || 'https://xcbqhpuvcjdmchbkrjsd.supabase.co';
const SB_KEY = process.env.SUPABASE_PUBLISHABLE_KEY || 'sb_publishable_DDJhH8vB4roYrjrOxiigNQ_yfdqPhB4';
const BUILDER_OWNER = 'Xcluice';
const BUILDER_REPO = 'XcluiceStudioBuilder';
const WORKFLOW_FILE = 'build-studio-app.yml';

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
  return new Promise((resolve) => {
    let raw = '';
    req.on('data', (chunk) => {
      raw += chunk;
      if (raw.length > 2 * 1024 * 1024) req.destroy();
    });
    req.on('end', () => {
      try {
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        resolve({});
      }
    });
    req.on('error', () => resolve({}));
  });
}

function getBearerToken(req) {
  const h = req.headers.authorization || req.headers.Authorization || '';
  return h.startsWith('Bearer ') ? h.slice(7).trim() : '';
}

async function verifyUser(token) {
  if (!token) return null;
  const r = await fetch(`${SB_URL}/auth/v1/user`, {
    headers: { apikey: SB_KEY, Authorization: `Bearer ${token}` }
  });
  if (!r.ok) return null;
  return r.json().catch(() => null);
}

function ghHeaders(ghToken) {
  return {
    Authorization: `Bearer ${ghToken}`,
    Accept: 'application/vnd.github+json',
    'Content-Type': 'application/json',
    'User-Agent': 'XcluicePlay-Studio/1.0',
    'X-GitHub-Api-Version': '2022-11-28'
  };
}

async function commitFilesToBuilder(ghToken, files, message) {
  const base = `https://api.github.com/repos/${BUILDER_OWNER}/${BUILDER_REPO}`;
  const headers = ghHeaders(ghToken);

  const refRes = await fetch(`${base}/git/ref/heads/main`, { headers });
  if (!refRes.ok) {
    const t = await refRes.text().catch(() => '');
    throw new Error(`Could not read builder branch (${refRes.status}): ${t.slice(0, 140)}`);
  }
  const refData = await refRes.json();
  const baseCommitSha = refData.object.sha;

  const commitRes = await fetch(`${base}/git/commits/${baseCommitSha}`, { headers });
  const commitData = await commitRes.json();
  const baseTreeSha = commitData.tree.sha;

  const treeEntries = [];
  for (const f of files) {
    const blobRes = await fetch(`${base}/git/blobs`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ content: f.content, encoding: 'utf-8' })
    });
    if (!blobRes.ok) throw new Error(`Blob upload failed (${blobRes.status})`);
    const blobData = await blobRes.json();
    treeEntries.push({
      path: f.path,
      mode: '100644',
      type: 'blob',
      sha: blobData.sha
    });
  }

  const treeRes = await fetch(`${base}/git/trees`, {
    method: 'POST',
    headers,
    body: JSON.stringify({ base_tree: baseTreeSha, tree: treeEntries })
  });
  if (!treeRes.ok) throw new Error(`Tree create failed (${treeRes.status})`);
  const treeData = await treeRes.json();

  const newCommitRes = await fetch(`${base}/git/commits`, {
    method: 'POST',
    headers,
    body: JSON.stringify({
      message,
      tree: treeData.sha,
      parents: [baseCommitSha]
    })
  });
  if (!newCommitRes.ok) throw new Error(`Commit create failed (${newCommitRes.status})`);
  const newCommit = await newCommitRes.json();

  const updateRefRes = await fetch(`${base}/git/refs/heads/main`, {
    method: 'PATCH',
    headers,
    body: JSON.stringify({ sha: newCommit.sha, force: false })
  });
  if (!updateRefRes.ok) throw new Error(`Branch update failed (${updateRefRes.status})`);
  return newCommit.sha;
}

module.exports = async (req, res) => {
  if (req.method === 'OPTIONS') return sendJson(res, 204, {});

  const ghToken = (process.env.GITHUB_TOKEN || '').trim();
  if (!ghToken) {
    return sendJson(res, 503, {
      ok: false,
      error: 'GITHUB_TOKEN env var is not set on Vercel yet. Add GITHUB_TOKEN in Vercel Settings → Environment Variables and redeploy.'
    });
  }

  const urlObj = new URL(req.url || '/api/studio', 'https://xcluice.vercel.app');
  const action = (urlObj.searchParams.get('action') || '').toLowerCase();

  try {
    // 1. Poll build status (public read by buildId)
    if (action === 'status' && req.method === 'GET') {
      const buildId = String(urlObj.searchParams.get('buildId') || '').trim();
      if (!buildId || !/^[a-zA-Z0-9_-]{4,40}$/.test(buildId)) {
        return sendJson(res, 400, { ok: false, error: 'Valid buildId is required.' });
      }

      const headers = ghHeaders(ghToken);
      const base = `https://api.github.com/repos/${BUILDER_OWNER}/${BUILDER_REPO}`;
      const tag = `build-${buildId}`;

      // Fast check: is the GitHub Release already published?
      const relRes = await fetch(`${base}/releases/tags/${encodeURIComponent(tag)}`, { headers });
      if (relRes.ok) {
        const rel = await relRes.json();
        const apk = Array.isArray(rel.assets)
          ? rel.assets.find((a) => String(a.name || '').toLowerCase().endsWith('.apk'))
          : null;
        if (apk && apk.browser_download_url) {
          return sendJson(res, 200, {
            ok: true,
            status: 'success',
            buildId,
            apkDownloadUrl: apk.browser_download_url,
            apkFileName: apk.name,
            apkSizeBytes: Number(apk.size || 0),
            releasePageUrl: rel.html_url || `https://github.com/${BUILDER_OWNER}/${BUILDER_REPO}/releases/tag/${tag}`
          });
        }
      }

      // Otherwise check workflow runs
      const runsRes = await fetch(`${base}/actions/workflows/${WORKFLOW_FILE}/runs?per_page=15`, { headers });
      if (!runsRes.ok) {
        return sendJson(res, 200, { ok: true, status: 'queued', buildId });
      }
      const runsData = await runsRes.json();
      const runs = Array.isArray(runsData.workflow_runs) ? runsData.workflow_runs : [];
      const match = runs.find((r) => String(r.display_title || r.name || '').includes(buildId));

      if (!match) {
        return sendJson(res, 200, { ok: true, status: 'queued', buildId });
      }

      if (match.status === 'completed' && match.conclusion !== 'success') {
        let errorLog = `Build failed (${match.conclusion || 'error'}).`;
        try {
          const jobsRes = await fetch(`${base}/actions/runs/${match.id}/jobs`, { headers });
          if (jobsRes.ok) {
            const jobsData = await jobsRes.json();
            const job = Array.isArray(jobsData.jobs) ? jobsData.jobs[0] : null;
            if (job && job.id) {
              const annRes = await fetch(`${base}/check-runs/${job.id}/annotations`, { headers });
              if (annRes.ok) {
                const anns = await annRes.json();
                if (Array.isArray(anns) && anns.length > 0) {
                  errorLog = anns.slice(0, 8).map((a) => a.message).join('\n');
                }
              }
            }
          }
        } catch {}

        return sendJson(res, 200, {
          ok: true,
          status: 'failure',
          conclusion: match.conclusion || 'failure',
          buildId,
          errorLog
        });
      }

      return sendJson(res, 200, {
        ok: true,
        status: match.status === 'completed' ? 'finalizing' : (match.status || 'in_progress'),
        buildId
      });
    }

    // 2. Trigger new APK build (requires signed-in Xcluice Play developer)
    if (action === 'build' && req.method === 'POST') {
      const token = getBearerToken(req);
      const user = await verifyUser(token);
      if (!user || !user.id) {
        return sendJson(res, 401, { ok: false, error: 'Please sign in to your Xcluice Play developer account first.' });
      }

      const body = await readBody(req);
      const appName = String(body.appName || '').trim().slice(0, 48);
      const rawPkg = String(body.packageName || '').trim().toLowerCase();
      const slug = (appName.toLowerCase().replace(/[^a-z0-9]+/g, '') || 'studioapp').slice(0, 24);
      const packageName = /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*){2,}$/.test(rawPkg)
        ? rawPkg
        : `com.xcluice.studio.${slug}`;
      const versionName = String(body.versionName || '1.0.0').trim().replace(/^v/i, '').slice(0, 16) || '1.0.0';
      const versionCode = Math.max(1, parseInt(body.versionCode || '1', 10) || 1);
      const accentColor = /^#[0-9A-Fa-f]{6}$/.test(String(body.accentColor || ''))
        ? String(body.accentColor)
        : '#01875F';
      const mainActivityKt = String(body.mainActivityKt || '').trim();
      const permissions = Array.isArray(body.permissions) ? body.permissions.slice(0, 8) : ['android.permission.INTERNET'];

      if (!appName || mainActivityKt.length < 40) {
        return sendJson(res, 400, { ok: false, error: 'App name and valid Kotlin MainActivity code are required.' });
      }

      const buildId = `st_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`;
      const configJson = JSON.stringify(
        {
          buildId,
          appName,
          packageName,
          versionName,
          versionCode,
          accentColor,
          permissions
        },
        null,
        2
      );

      await commitFilesToBuilder(
        ghToken,
        [
          { path: `builds/${buildId}/config.json`, content: configJson },
          { path: `builds/${buildId}/MainActivity.kt`, content: mainActivityKt }
        ],
        `Studio build ${buildId}: ${appName} (${packageName} v${versionName})`
      );

      const dispatchRes = await fetch(
        `https://api.github.com/repos/${BUILDER_OWNER}/${BUILDER_REPO}/actions/workflows/${WORKFLOW_FILE}/dispatches`,
        {
          method: 'POST',
          headers: ghHeaders(ghToken),
          body: JSON.stringify({
            ref: 'main',
            inputs: { build_id: buildId }
          })
        }
      );

      if (!dispatchRes.ok) {
        const errText = await dispatchRes.text().catch(() => '');
        return sendJson(res, 502, {
          ok: false,
          error: `GitHub Actions dispatch failed (${dispatchRes.status}): ${errText.slice(0, 160)}`
        });
      }

      return sendJson(res, 200, {
        ok: true,
        buildId,
        appName,
        packageName,
        versionName,
        tag: `build-${buildId}`
      });
    }

    return sendJson(res, 400, { ok: false, error: `Unknown studio action: ${action}` });
  } catch (err) {
    return sendJson(res, 500, { ok: false, error: err && err.message ? err.message : 'Studio server error' });
  }
};
