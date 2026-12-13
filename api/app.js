// Branded Shareable App Landing Page: https://xcluice.vercel.app/app/<id>
const SB_URL = process.env.SUPABASE_URL || 'https://xcbqhpuvcjdmchbkrjsd.supabase.co';
const SB_KEY = process.env.SUPABASE_PUBLISHABLE_KEY || 'sb_publishable_DDJhH8vB4roYrjrOxiigNQ_yfdqPhB4';

function esc(s) {
  return String(s || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

module.exports = async (req, res) => {
  const urlObj = new URL(req.url || '/api/app', 'https://xcluice.vercel.app');
  const id = String(urlObj.searchParams.get('id') || '').trim();
  if (!id) {
    res.statusCode = 302;
    res.setHeader('Location', 'https://github.com/Xcluice/XcluicePlay/releases/latest');
    return res.end();
  }

  try {
    const r = await fetch(`${SB_URL}/rest/v1/play_apps?id=eq.${encodeURIComponent(id)}&select=*`, {
      headers: { apikey: SB_KEY }
    });
    const rows = r.ok ? await r.json().catch(() => []) : [];
    const row = Array.isArray(rows) && rows.length > 0 ? rows[0] : null;
    if (!row) {
      res.statusCode = 404;
      res.setHeader('Content-Type', 'text/html; charset=utf-8');
      return res.end(
        '<!doctype html><html><body style="font-family:system-ui;background:#0b0f14;color:#fff;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0"><div style="text-align:center"><h2>App not found on Xcluice Play</h2><p><a href="https://github.com/Xcluice/XcluicePlay/releases/latest" style="color:#10b981;font-weight:600;text-decoration:none">Get Xcluice Play</a></p></div></body></html>'
      );
    }

    const name = row.name || 'App';
    const developer = row.developer || 'Xcluice Developer';
    const category = row.category || 'Apps';
    const version = row.version_tag || 'v1.0.0';
    const summary = row.summary || `Download ${name} (${version}) on Xcluice Play.`;
    const iconUrl = row.icon_url || '';
    const dlUrl = row.apk_download_url || row.release_page_url || 'https://github.com/Xcluice/XcluicePlay/releases/latest';
    const sizeBytes = Number(row.apk_size_bytes || 0);
    const sizeMb = sizeBytes > 0 ? `${(sizeBytes / (1024 * 1024)).toFixed(2)} MB` : 'Android 8.0+';
    const shots = Array.isArray(row.screenshot_urls) ? row.screenshot_urls.slice(0, 6) : [];
    const shotsHtml = shots
      .map(
        (u) =>
          `<img src="${esc(u)}" alt="Screenshot" style="height:260px;border-radius:14px;border:1px solid rgba(255,255,255,.1);object-fit:cover;flex:0 0 auto"/>`
      )
      .join('');

    const html = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>${esc(name)} by ${esc(developer)} — Xcluice Play</title>
<meta property="og:title" content="${esc(name)} by ${esc(developer)}"/>
<meta property="og:description" content="${esc(summary)}"/>
${iconUrl ? `<meta property="og:image" content="${esc(iconUrl)}"/>` : ''}
<meta property="og:type" content="website"/>
<meta name="theme-color" content="#01875F"/>
</head>
<body style="margin:0;background:#0b0f14;color:#f3f4f6;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;min-height:100vh;display:flex;justify-content:center;padding:20px 14px;box-sizing:border-box">
  <div style="width:100%;max-width:460px;background:#131a22;border:1px solid rgba(255,255,255,.08);border-radius:22px;padding:22px;box-sizing:border-box;align-self:flex-start">
    <div style="font-size:12px;letter-spacing:.08em;text-transform:uppercase;color:#10b981;font-weight:700;margin-bottom:14px">Xcluice Play</div>
    <div style="display:flex;gap:14px;align-items:center;margin-bottom:18px">
      ${
        iconUrl
          ? `<img src="${esc(iconUrl)}" alt="${esc(name)}" style="width:68px;height:68px;border-radius:16px;object-fit:cover;background:#1f2937"/>`
          : `<div style="width:68px;height:68px;border-radius:16px;background:#01875F;display:flex;align-items:center;justify-content:center;font-size:28px;font-weight:800;color:#fff">${esc(name.slice(0, 1))}</div>`
      }
      <div>
        <h1 style="margin:0;font-size:21px;line-height:1.2">${esc(name)}</h1>
        <div style="color:#9ca3af;font-size:13.5px;margin-top:4px">${esc(developer)} · ${esc(category)}</div>
        <div style="color:#6ee7b7;font-size:12px;margin-top:4px">${esc(version)} · ${esc(sizeMb)}</div>
      </div>
    </div>
    <a href="${esc(dlUrl)}" style="display:block;text-align:center;background:#01875F;color:#fff;text-decoration:none;font-weight:700;padding:13px 16px;border-radius:999px;font-size:15px;margin-bottom:16px">Download APK</a>
    <p style="color:#d1d5db;font-size:14px;line-height:1.5;margin:0 0 16px">${esc(summary)}</p>
    ${shotsHtml ? `<div style="display:flex;gap:10px;overflow-x:auto;padding-bottom:8px;margin-bottom:14px">${shotsHtml}</div>` : ''}
    <div style="border-top:1px solid rgba(255,255,255,.08);padding-top:12px;display:flex;justify-content:space-between;align-items:center;font-size:12px;color:#9ca3af">
      <span>Published on Xcluice Play</span>
      <a href="https://github.com/Xcluice/XcluicePlay/releases/latest" style="color:#10b981;text-decoration:none;font-weight:600">Get Xcluice Play →</a>
    </div>
  </div>
</body>
</html>`;
    res.statusCode = 200;
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.setHeader('Cache-Control', 'public, s-maxage=30, stale-while-revalidate=120');
    return res.end(html);
  } catch {
    res.statusCode = 500;
    res.setHeader('Content-Type', 'text/plain');
    return res.end('Error loading app page');
  }
};
