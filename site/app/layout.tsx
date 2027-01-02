import type { Metadata, Viewport } from 'next'
import localFont from 'next/font/local'
import './globals.css'
import { SITE_URL } from '@/lib/site'

/**
 * The site's three typefaces, served from the app's own copies rather than
 * fetched from Google Fonts at build time.
 *
 * Self-hosting keeps the build reproducible — a build machine that cannot
 * reach fonts.googleapis.com used to fail outright — and it means the site and
 * the Android app are set in the very same files, so the wordmark on the page
 * and the one in the app are the same drawing.
 *
 * Inter stands in for SF Pro Display, the Ghost Music app's typeface, exactly
 * as it does in the app: SF Pro is Apple's, and its licence does not allow
 * serving it as a web font.
 */
const jakarta = localFont({
  src: [
    { path: './fonts/plus-jakarta-sans-latin-400-normal.woff2', weight: '400' },
    { path: './fonts/plus-jakarta-sans-latin-500-normal.woff2', weight: '500' },
    { path: './fonts/plus-jakarta-sans-latin-600-normal.woff2', weight: '600' },
    { path: './fonts/plus-jakarta-sans-latin-700-normal.woff2', weight: '700' },
    { path: './fonts/plus-jakarta-sans-latin-800-normal.woff2', weight: '800' },
  ],
  display: 'swap',
  variable: '--font-jakarta',
})

const inter = localFont({
  src: [
    { path: './fonts/inter-latin-400-normal.woff2', weight: '400' },
    { path: './fonts/inter-latin-500-normal.woff2', weight: '500' },
    { path: './fonts/inter-latin-600-normal.woff2', weight: '600' },
    { path: './fonts/inter-latin-700-normal.woff2', weight: '700' },
    { path: './fonts/inter-latin-800-normal.woff2', weight: '800' },
  ],
  display: 'swap',
  variable: '--font-inter',
})

const jetbrains = localFont({
  src: [
    { path: './fonts/jetbrains-mono-latin-400-normal.woff2', weight: '400' },
    { path: './fonts/jetbrains-mono-latin-500-normal.woff2', weight: '500' },
    { path: './fonts/jetbrains-mono-latin-600-normal.woff2', weight: '600' },
  ],
  display: 'swap',
  variable: '--font-mono-jb',
})

const TITLE = 'Ghost Music — Aesthetic Music Streaming'
const DESCRIPTION =
  'The open-source music player for Android, in the interface of BitChord. Beat-matched Automix, character-synced lyrics, Discord Rich Presence and a monthly Replay of everything you played. Free, GPLv3, no ads, no tracking.'

export const metadata: Metadata = {
  // Resolves every relative URL below — and the generated OG image — against
  // the deployed origin. Without it Next emits relative social tags, which
  // crawlers cannot follow.
  metadataBase: new URL(SITE_URL),
  title: {
    default: TITLE,
    // Any future route gets the brand appended rather than restating it.
    template: '%s · Ghost Music',
  },
  description: DESCRIPTION,
  applicationName: 'Ghost Music',
  category: 'music',
  keywords: [
    'Ghost Music',
    'aesthetic music streaming',
    'YouTube Music client',
    'Android music player',
    'open source music player',
    'Automix',
    'synced lyrics',
    'Replay',
    'Discord Rich Presence',
    'Last.fm scrobbler',
    'APK download',
  ],
  authors: [{ name: 'Gost-co', url: 'https://github.com/Gost-co' }],
  creator: 'Gost-co',
  publisher: 'Gost-co',
  // One page, one canonical. Stops preview deployments and any ?query variant
  // from competing with production in the index.
  alternates: { canonical: '/' },
  robots: {
    index: true,
    follow: true,
    googleBot: {
      index: true,
      follow: true,
      'max-image-preview': 'large',
      'max-snippet': -1,
      'max-video-preview': -1,
    },
  },
  openGraph: {
    title: TITLE,
    description: DESCRIPTION,
    // The site itself, not the repository — this is what gets crawled and
    // unfurled, and pointing it at GitHub handed the link equity away.
    url: '/',
    siteName: 'Ghost Music',
    locale: 'en_US',
    type: 'website',
  },
  twitter: {
    card: 'summary_large_image',
    title: TITLE,
    description: DESCRIPTION,
    creator: '@Gost-co',
  },
  // Icons come from the file conventions in `app/`: `favicon.ico` (16/32/48,
  // served at the root where Google's favicon crawler always looks),
  // `icon.svg` and `apple-icon.png`. Next emits their <link> tags with a
  // content hash in the URL, so replacing the artwork busts every cache.
}

export const viewport: Viewport = {
  themeColor: '#000000',
  colorScheme: 'dark',
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={`${jakarta.variable} ${inter.variable} ${jetbrains.variable}`}>
      {/* Browser extensions stamp attributes on <body> (e.g. __processed_…) before React
          hydrates. This ignores attribute differences on this one element only; mismatches
          in the page itself are still reported. */}
      <body className="antialiased" suppressHydrationWarning>
        <a
          href="#main-content"
          className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[100] focus:rounded-lg focus:bg-white focus:px-4 focus:py-2 focus:text-sm focus:font-medium focus:text-black"
        >
          Skip to content
        </a>
        {children}
      </body>
    </html>
  )
}
