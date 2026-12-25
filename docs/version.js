// Keeps displayed release version in sync with the latest GitHub Release.
// Falls back silently to the static markup if offline or rate-limited.
(() => {
  const CACHE_KEY = "framex_latest_tag";
  const applyTag = (tag) => {
    if (!tag) return;
    document.querySelectorAll("[data-latest-version]").forEach((el) => {
      el.textContent = tag;
    });
    document.querySelectorAll("[data-download-cta]").forEach((el) => {
      el.textContent = `Download ${tag}`;
    });
  };

  try {
    const cached = sessionStorage.getItem(CACHE_KEY);
    if (cached) {
      applyTag(cached);
      return;
    }
  } catch {
    // sessionStorage may be unavailable in restricted contexts.
  }

  fetch("https://api.github.com/repos/MaheshSharan/FrameX-Android/releases/latest")
    .then((res) => (res.ok ? res.json() : null))
    .then((data) => {
      const tag = data && typeof data.tag_name === "string" ? data.tag_name.trim() : "";
      if (!tag) return;
      try {
        sessionStorage.setItem(CACHE_KEY, tag);
      } catch {}
      applyTag(tag);
    })
    .catch(() => {});
})();
