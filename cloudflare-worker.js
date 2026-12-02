/**
 * QUREO EG — Lightweight Cloudflare Worker CORS & Cookie Proxy
 * Deploy to Cloudflare Workers and paste the worker URL into app_config.proxy_url in Supabase.
 *
 * Allowed upstream hosts are restricted to Qureo and SPX domains for security.
 */
const ALLOWED_HOSTS = new Set([
  "me-portal.qureo.education",
  "me-tp.qureo.education",
  "egy.app.spx-learning-square.com",
]);

function corsHeaders(origin) {
  return {
    "Access-Control-Allow-Origin": origin || "*",
    "Access-Control-Allow-Methods": "GET, POST, PUT, PATCH, DELETE, OPTIONS",
    "Access-Control-Allow-Headers":
      "Content-Type, Authorization, X-Target-URL, X-Proxy-Cookie, X-Proxy-Origin, X-Proxy-Referer, X-Proxy-Redirect, Accept, Accept-Language",
    "Access-Control-Expose-Headers":
      "X-Proxy-Set-Cookie, X-Proxy-Location, X-Proxy-Status, Content-Type",
    "Access-Control-Max-Age": "86400",
  };
}

export default {
  async fetch(request) {
    const reqOrigin = request.headers.get("Origin") || "*";

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: corsHeaders(reqOrigin),
      });
    }

    try {
      const incomingUrl = new URL(request.url);
      const targetUrlStr =
        request.headers.get("X-Target-URL") || incomingUrl.searchParams.get("url");

      if (!targetUrlStr) {
        return new Response(
          JSON.stringify({ error: "Missing target URL (?url= or X-Target-URL header)" }),
          {
            status: 400,
            headers: {
              "Content-Type": "application/json",
              ...corsHeaders(reqOrigin),
            },
          }
        );
      }

      const targetUrl = new URL(targetUrlStr);
      if (!ALLOWED_HOSTS.has(targetUrl.hostname)) {
        return new Response(
          JSON.stringify({ error: `Host not allowed: ${targetUrl.hostname}` }),
          {
            status: 403,
            headers: {
              "Content-Type": "application/json",
              ...corsHeaders(reqOrigin),
            },
          }
        );
      }

      const forwardHeaders = new Headers();
      const contentType = request.headers.get("Content-Type");
      if (contentType) forwardHeaders.set("Content-Type", contentType);

      const accept = request.headers.get("Accept");
      if (accept) forwardHeaders.set("Accept", accept);

      const acceptLang = request.headers.get("Accept-Language") || "en-US,en;q=0.9,ar;q=0.8";
      forwardHeaders.set("Accept-Language", acceptLang);

      const proxyCookie = request.headers.get("X-Proxy-Cookie");
      if (proxyCookie) forwardHeaders.set("Cookie", proxyCookie);

      const proxyOrigin = request.headers.get("X-Proxy-Origin");
      if (proxyOrigin) forwardHeaders.set("Origin", proxyOrigin);

      const proxyReferer = request.headers.get("X-Proxy-Referer");
      if (proxyReferer) forwardHeaders.set("Referer", proxyReferer);

      forwardHeaders.set(
        "User-Agent",
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
      );

      const redirectMode =
        request.headers.get("X-Proxy-Redirect") === "manual" ? "manual" : "follow";

      const hasBody = !["GET", "HEAD"].includes(request.method.toUpperCase());
      const body = hasBody ? await request.arrayBuffer() : undefined;

      const upstreamResp = await fetch(targetUrl.toString(), {
        method: request.method,
        headers: forwardHeaders,
        body,
        redirect: redirectMode,
      });

      const respHeaders = new Headers(corsHeaders(reqOrigin));
      const upstreamContentType = upstreamResp.headers.get("Content-Type");
      if (upstreamContentType) respHeaders.set("Content-Type", upstreamContentType);

      const location = upstreamResp.headers.get("Location");
      if (location) respHeaders.set("X-Proxy-Location", location);

      // Collect all Set-Cookie headers safely
      const setCookies =
        typeof upstreamResp.headers.getSetCookie === "function"
          ? upstreamResp.headers.getSetCookie()
          : upstreamResp.headers.get("Set-Cookie")
            ? [upstreamResp.headers.get("Set-Cookie")]
            : [];

      if (setCookies.length > 0) {
        respHeaders.set("X-Proxy-Set-Cookie", JSON.stringify(setCookies));
      }

      respHeaders.set("X-Proxy-Status", String(upstreamResp.status));

      const respBody = await upstreamResp.arrayBuffer();
      return new Response(respBody, {
        status: upstreamResp.status,
        headers: respHeaders,
      });
    } catch (err) {
      return new Response(
        JSON.stringify({ error: err?.message || "Proxy error" }),
        {
          status: 502,
          headers: {
            "Content-Type": "application/json",
            ...corsHeaders(reqOrigin),
          },
        }
      );
    }
  },
};
