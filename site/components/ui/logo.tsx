import Image from 'next/image'
import { cn } from '@/lib/utils'

/**
 * The shipped logo artwork, used directly rather than redrawn.
 *
 * Both files are white-on-transparent, which is why nothing here tints them:
 * they are already the right colour for this canvas, and a `currentColor` SVG
 * would only be a second source of truth to keep in sync.
 */

/**
 * The mark on its own, for anywhere a small Ghost Music icon is needed.
 *
 * The wave comes from the app's own launcher icon, drawn from the same vector
 * as the Android adaptive icon, so the site and the app wear the same mark.
 * `unoptimized` skips the image optimizer — there is nothing to optimize
 * about a 1 KB vector anyway.
 */
export function LogoMark({ className }: { className?: string }) {
  return (
    <Image
      src="/logo-mark.svg"
      alt=""
      aria-hidden
      width={730}
      height={730}
      unoptimized
      className={cn('h-auto w-7 shrink-0', className)}
    />
  )
}

/**
 * The full lockup — mark plus wordmark — for the header and footer.
 *
 * The wordmark is live text set in the site's own typeface rather than
 * outlined paths, so it stays crisp at every size and picks up the font the
 * rest of the page uses.
 */
export function LogoWordmark({ className }: { className?: string }) {
  return (
    <span className={cn('flex items-center gap-2.5', className)}>
      <LogoMark className="w-8" />
      <span className="text-[15px] font-semibold tracking-[-0.01em] text-white">
        Ghost Music
      </span>
    </span>
  )
}
