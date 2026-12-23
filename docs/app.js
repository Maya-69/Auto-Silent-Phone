(function () {
  const REPO = "Maya-69/Auto-Silent-Phone";
  const RELEASES_API = `https://api.github.com/repos/${REPO}/releases/latest`;

  const el = (id) => document.getElementById(id);

  function formatBytes(bytes) {
    if (!bytes || isNaN(bytes)) return "";
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  }

  function formatDate(iso) {
    if (!iso) return "";
    const d = new Date(iso);
    if (isNaN(d.getTime())) return iso;
    return d.toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" });
  }

  function extractShaFromBody(body) {
    if (!body) return null;
    const match = body.match(/\b([a-fA-F0-9]{64})\b/);
    return match ? match[1].toUpperCase() : null;
  }

  function applyRelease(info) {
    const version = info.version || "Latest";
    const fileName = info.fileName || "ShutUp.apk";
    const sha = (info.sha256 || "See release notes").toUpperCase();
    const downloadUrl = info.downloadUrl || `https://github.com/${REPO}/releases/latest`;
    const releaseUrl = info.releaseUrl || `https://github.com/${REPO}/releases`;
    const kind = info.kind || "Installable APK";
    const size = info.sizeLabel || formatBytes(info.sizeBytes);
    const date = formatDate(info.publishedAt);

    el("hero-version-pill").textContent = `${version} · ${info.minAndroid || "Android 15+"}`;
    el("release-version").textContent = version;
    el("release-kind").textContent = kind;
    el("release-android").textContent = info.minAndroid || "Android 15+";
    el("release-title").textContent = `ShutUp ${version}`;

    const parts = [fileName];
    if (size) parts.push(size);
    if (date) parts.push(date);
    el("release-meta").textContent = parts.join(" · ");

    el("hero-download-btn").href = downloadUrl;
    el("card-download-btn").href = downloadUrl;
    el("hero-download-btn").textContent = `Download ${version}`;
    el("release-notes-link").href = releaseUrl;

    el("sha256-value").textContent = sha;
    el("cmd-windows").textContent = `certutil -hashfile ${fileName} SHA256`;
    el("cmd-unix").textContent = `sha256sum ${fileName}`;
  }

  async function loadFromLocalJson() {
    const res = await fetch(`./release.json?t=${Date.now()}`, { cache: "no-store" });
    if (!res.ok) throw new Error("No release.json");
    return res.json();
  }

  async function loadFromGitHubApi() {
    const res = await fetch(RELEASES_API, {
      headers: { Accept: "application/vnd.github+json" }
    });
    if (!res.ok) throw new Error("GitHub API unavailable");
    const data = await res.json();
    const apk = (data.assets || []).find((a) => a.name && a.name.endsWith(".apk"));
    return {
      version: data.tag_name,
      fileName: apk ? apk.name : "ShutUp.apk",
      downloadUrl: apk ? apk.browser_download_url : data.html_url,
      releaseUrl: data.html_url,
      sha256: extractShaFromBody(data.body) || "See release notes",
      sizeBytes: apk ? apk.size : null,
      publishedAt: data.published_at,
      kind: apk && apk.name.includes("debug") ? "Debug-signed APK" : "Signed Release APK",
      minAndroid: "Android 15+"
    };
  }

  async function init() {
    let local = null;
    try {
      local = await loadFromLocalJson();
      applyRelease(local);
    } catch (_) {
      // Ignore; GitHub API fallback below handles fresh deployments.
    }

    try {
      const live = await loadFromGitHubApi();
      // Prefer live GitHub Release if it has a real hash/URL or newer version
      if (!local || !local.sha256 || local.sha256.startsWith("Check") || live.version !== local.version) {
        applyRelease(live);
      }
    } catch (_) {
      if (!local) {
        el("hero-version-pill").textContent = "Android 15+";
        el("release-meta").textContent = "Visit GitHub Releases to download the latest APK.";
      }
    }
  }

  function showToast(msg) {
    const toast = el("toast");
    toast.textContent = msg;
    toast.classList.add("show");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => toast.classList.remove("show"), 1800);
  }

  el("copy-hash-btn").addEventListener("click", async () => {
    const text = el("sha256-value").textContent.trim();
    if (!text) return;
    try {
      await navigator.clipboard.writeText(text);
      showToast("SHA-256 copied!");
    } catch (_) {
      showToast("Select and copy the hash manually");
    }
  });

  init();
})();
