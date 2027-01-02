import { getTelemetry } from '@/lib/github'

/**
 * The download endpoint: the APK, served under the name the product promises.
 *
 * GitHub normalises release asset names — it rewrites a space to a dot — so
 * the asset published as "Ghost Music.apk" is stored as "Ghost.Music.apk" and
 * is served with that name in its `Content-Disposition`. A link straight at
 * the release therefore hands people a file called `Ghost.Music.apk`, which
 * is not the file this site says it is giving them.
 *
 * This route fetches the asset server-side and re-serves the bytes with the
 * name written properly. The `filename*` parameter carries the same name in
 * RFC 5987 form for clients that prefer it, and the plain `filename` is the
 * fallback everyone else reads.
 *
 * Fetching server-side rather than redirecting also keeps the download on
 * this origin, so the `download` attribute on the link is honoured and the
 * browser saves the file instead of navigating to it.
 */
export const revalidate = 300

/**
 * Always executed per request, never prerendered.
 *
 * The response body is the APK itself — tens of megabytes. Baking that into
 * the build output would freeze whichever release happened to be current at
 * build time, and would put a binary copy of the app into the deployment.
 */
export const dynamic = 'force-dynamic'

const APK_FILENAME = 'Ghost Music.apk'

export async function GET() {
  const telemetry = await getTelemetry()
  const asset = telemetry.latest?.apk

  if (!asset) {
    return new Response('No published APK yet — check the releases page.', {
      status: 404,
      headers: { 'Content-Type': 'text/plain; charset=utf-8' },
    })
  }

  try {
    const upstream = await fetch(asset.downloadUrl, {
      headers: { 'User-Agent': 'ghost-music-landing' },
      // The release asset lives behind a signed, expiring redirect.
      redirect: 'follow',
    })

    if (!upstream.ok || !upstream.body) {
      throw new Error(`upstream returned ${upstream.status}`)
    }

    return new Response(upstream.body, {
      status: 200,
      headers: {
        'Content-Type': 'application/vnd.android.package-archive',
        'Content-Disposition': `attachment; filename="${APK_FILENAME}"; filename*=UTF-8''Ghost%20Music.apk`,
        'Content-Length': String(upstream.headers.get('content-length') ?? asset.size),
        // The bytes behind a given release never change, so let the edge keep
        // them. The name and the upstream URL do change per release, which is
        // what the shorter window covers.
        'Cache-Control': 'public, max-age=300, s-maxage=3600, stale-while-revalidate=86400',
        'X-Content-Type-Options': 'nosniff',
      },
    })
  } catch (error) {
    return new Response(
      `The APK could not be fetched from the release: ${(error as Error).message}`,
      { status: 502, headers: { 'Content-Type': 'text/plain; charset=utf-8' } },
    )
  }
}
