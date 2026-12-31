import { serve } from "https://deno.land/std@0.177.0/http/server.ts";

const VIXSRC_BASE = "https://vixsrc.to";
const COMMON_HEADERS = {
  "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  "Accept": "application/json, text/plain, */*",
  "X-Requested-With": "XMLHttpRequest",
  "Referer": `${VIXSRC_BASE}/`
};

async function resolveVixSrc(tmdbId: string, season: string | null, episode: string | null, lang = "en") {
  const apiPath = season && episode
    ? `/api/tv/${tmdbId}/${season}/${episode}?lang=${lang}`
    : `/api/movie/${tmdbId}?lang=${lang}`;

  const resp = await fetch(`${VIXSRC_BASE}${apiPath}`, { headers: COMMON_HEADERS });
  if (!resp.ok) throw new Error(`VixSrc API error: ${resp.status}`);

  const data = await resp.json();
  const embedUrl = data.src.startsWith("http") ? data.src : `${VIXSRC_BASE}${data.src}`;

  const embedResp = await fetch(embedUrl, { headers: COMMON_HEADERS });
  const html = await embedResp.text();

  const videoIdMatch = html.match(/id:\s*'([0-9a-zA-Z_-]+)'/);
  const tokenMatch = html.match(/token['"]?\s*:\s*['\"]([^'\"]+)['\"]/);
  const expiresMatch = html.match(/expires['"]?\s*:\s*['\"]([^'\"]+)['\"]/);

  if (!videoIdMatch || !tokenMatch || !expiresMatch) {
    throw new Error("Failed to parse video tokens");
  }

  const canFHD = html.includes("window.canPlayFHD = true");
  let playlistUrl = `${VIXSRC_BASE}/playlist/${videoIdMatch[1]}?token=${tokenMatch[1]}&expires=${expiresMatch[1]}&b=1&lang=${lang}`;
  if (canFHD) playlistUrl += "&h=1";

  return {
    streamUrl: playlistUrl,
    headers: {
      "Referer": embedUrl,
      "User-Agent": COMMON_HEADERS["User-Agent"]
    }
  };
}

serve(async (req: Request) => {
  const url = new URL(req.url);
  const pathParts = url.pathname.split("/").filter(Boolean);

  if (pathParts[0] === "movie" && pathParts[1]) {
    try {
      const data = await resolveVixSrc(pathParts[1], null, null, url.searchParams.get("lang") || "en");
      return new Response(JSON.stringify({ success: true, data }), { headers: { "Content-Type": "application/json" } });
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e);
      return new Response(JSON.stringify({ success: false, error: msg }), { status: 500 });
    }
  }

  if (pathParts[0] === "tv" && pathParts[1] && pathParts[2] && pathParts[3]) {
    try {
      const data = await resolveVixSrc(pathParts[1], pathParts[2], pathParts[3], url.searchParams.get("lang") || "en");
      return new Response(JSON.stringify({ success: true, data }), { headers: { "Content-Type": "application/json" } });
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e);
      return new Response(JSON.stringify({ success: false, error: msg }), { status: 500 });
    }
  }

  return new Response("Not Found", { status: 404 });
});
