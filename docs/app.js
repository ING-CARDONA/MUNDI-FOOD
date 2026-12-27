(() => {
  "use strict";

  const REPO = "ING-CARDONA/MUNDI-FOOD";
  const RELEASES_URL = `https://github.com/${REPO}/releases`;
  const CDN_LATEST = `https://github.com/${REPO}/releases/latest/download/latest.json`;
  const API_LATEST = `https://api.github.com/repos/${REPO}/releases/latest`;
  const API_RELEASES = `https://api.github.com/repos/${REPO}/releases?per_page=10`;

  const $ = (id) => document.getElementById(id);

  function setText(id, value) {
    const el = $(id);
    if (el) el.textContent = value;
  }

  function formatDate(raw) {
    if (!raw) return "Reciente";
    const date = new Date(raw);
    if (Number.isNaN(date.getTime())) return "Reciente";
    return date.toLocaleDateString("es-CO", { day: "2-digit", month: "short", year: "numeric" });
  }

  async function fetchJson(url, timeoutMs = 9000) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const response = await fetch(url, { cache: "no-store", signal: controller.signal });
      if (!response.ok) throw new Error(`HTTP ${response.status} en ${url}`);
      return await response.json();
    } finally {
      clearTimeout(timer);
    }
  }

  function normalizeManifest(data, fallbackApi) {
    if (data && data.versionName && data.apkUrl) {
      return {
        versionName: String(data.versionName),
        versionCode: data.versionCode ?? null,
        apkUrl: String(data.apkUrl),
        releaseNotes: String(data.releaseNotes || "Actualización de MUNDI FOOD · ARCUS"),
        sha256: data.sha256 ? String(data.sha256) : "",
        forceUpdate: Boolean(data.forceUpdate),
        publishedAt: data.publishedAt || fallbackApi?.published_at || null,
      };
    }
    if (fallbackApi && fallbackApi.tag_name) {
      const apk = (fallbackApi.assets || []).find((a) => a.name.endsWith(".apk"));
      return {
        versionName: fallbackApi.tag_name.replace(/^v/, ""),
        versionCode: null,
        apkUrl: apk?.browser_download_url || fallbackApi.html_url,
        releaseNotes: (fallbackApi.body || "Nueva versión de MUNDI FOOD").trim(),
        sha256: "",
        forceUpdate: false,
        publishedAt: fallbackApi.published_at,
      };
    }
    return null;
  }

  async function loadLatest() {
    const cacheBust = `?t=${Date.now()}`;
    let api = null;
    try {
      api = await fetchJson(API_LATEST);
    } catch (_) {
      // GitHub API is rate-limited; fall back to the static manifests.
    }

    for (const source of [`./latest.json${cacheBust}`, CDN_LATEST]) {
      try {
        const data = await fetchJson(source);
        const release = normalizeManifest(data, api);
        if (release) return release;
      } catch (_) {
        // Try next source.
      }
    }
    return normalizeManifest(null, api);
  }

  function renderLatest(release) {
    const button = $("download-button");
    if (release) {
      button.href = release.apkUrl;
      button.setAttribute("aria-disabled", "false");
      setText("download-label", `Descargar MUNDI FOOD v${release.versionName}`);
      setText("release-version", `v${release.versionName}`);
      setText("release-title", `MUNDI FOOD v${release.versionName}`);
      setText("release-notes", release.releaseNotes);
      setText("release-code", release.versionCode != null ? `#${release.versionCode}` : "—");
      setText("release-date", formatDate(release.publishedAt));
      setText("release-size", release.forceUpdate ? "Actualización obligatoria" : "APK Android");
      setText("release-sha256", release.sha256 || "Publicado en GitHub Releases");
      $("release-direct-link").href = release.apkUrl;
      const status = $("download-status");
      status.classList.remove("error");
      status.textContent = "El botón se actualiza automáticamente cada vez que se publica una nueva versión.";
    } else {
      button.href = RELEASES_URL;
      button.setAttribute("aria-disabled", "false");
      setText("download-label", "Ver descargas en GitHub");
      setText("release-notes", "No se pudo consultar el manifiesto automático. Puedes descargar el APK directamente desde GitHub Releases.");
      setText("release-sha256", "—");
      const status = $("download-status");
      status.classList.add("error");
      status.textContent = "Sin conexión con el manifiesto · usando GitHub Releases como respaldo.";
    }
  }

  function renderVersionRow(item) {
    const row = document.createElement("div");
    row.className = "version-row";

    const main = document.createElement("div");
    main.className = "version-row-main";
    const title = document.createElement("strong");
    const version = (item.versionName || item.tag_name || "").replace(/^v/, "");
    title.textContent = version ? `MUNDI FOOD v${version}` : "Versión publicada";
    const notes = document.createElement("p");
    notes.textContent = (item.releaseNotes || item.body || "Actualización de MUNDI FOOD · ARCUS").trim().split("\n")[0].slice(0, 180);
    main.append(title, notes);

    const actions = document.createElement("div");
    actions.className = "version-row-actions";
    const date = document.createElement("time");
    date.textContent = formatDate(item.publishedAt || item.published_at);
    const link = document.createElement("a");
    link.className = "mini-btn";
    const url = item.apkUrl || (item.assets || []).find((a) => a.name.endsWith(".apk"))?.browser_download_url || item.html_url || RELEASES_URL;
    link.href = url;
    link.textContent = "Descargar";
    actions.append(date, link);

    row.append(main, actions);
    return row;
  }

  async function loadVersions() {
    const container = $("versions-list");
    try {
      const local = await fetchJson(`./versions.json?t=${Date.now()}`);
      const items = Array.isArray(local) ? local : local.releases;
      if (Array.isArray(items) && items.length) {
        container.replaceChildren(...items.map(renderVersionRow));
        return;
      }
    } catch (_) {
      // Fall back to GitHub API.
    }
    try {
      const releases = await fetchJson(API_RELEASES);
      if (Array.isArray(releases) && releases.length) {
        container.replaceChildren(...releases.map(renderVersionRow));
        return;
      }
    } catch (_) {
      // Fall back to direct releases page.
    }
    container.replaceChildren();
    const p = document.createElement("p");
    p.className = "muted";
    p.textContent = "Consulta el historial completo en ";
    const a = document.createElement("a");
    a.href = RELEASES_URL;
    a.textContent = "GitHub Releases";
    p.append(a);
    container.append(p);
  }

  loadLatest().then(renderLatest);
  loadVersions();
})();
