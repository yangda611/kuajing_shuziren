import { gsap } from 'gsap'

/**
 * Fade-in + slide up from bottom, staggered.
 * Use on a container's children.
 */
export function animatePageEnter(selector: string, delay = 0) {
  gsap.from(selector, {
    y: 30,
    opacity: 0,
    duration: 0.6,
    stagger: 0.1,
    ease: 'power2.out',
    delay,
    clearProps: 'transform,opacity',
  })
}

/**
 * Slide in from left.
 */
export function animateSlideInLeft(selector: string, delay = 0) {
  gsap.from(selector, {
    x: -40,
    opacity: 0,
    duration: 0.5,
    ease: 'power2.out',
    delay,
    clearProps: 'transform,opacity',
  })
}

/**
 * Slide in from right.
 */
export function animateSlideInRight(selector: string, delay = 0) {
  gsap.from(selector, {
    x: 40,
    opacity: 0,
    duration: 0.5,
    ease: 'power2.out',
    delay,
    clearProps: 'transform,opacity',
  })
}

/**
 * Scale + fade in from center.
 */
export function animateScaleIn(selector: string, delay = 0) {
  gsap.from(selector, {
    scale: 0.92,
    opacity: 0,
    duration: 0.5,
    ease: 'back.out(1.2)',
    delay,
    clearProps: 'transform,opacity',
  })
}

/**
 * Step transition — current slides out left, next slides in from right.
 */
export function animateStepTransition(outSelector: string, inSelector: string) {
  const tl = gsap.timeline()
  tl.to(outSelector, {
    x: -30,
    opacity: 0,
    duration: 0.25,
    ease: 'power1.in',
  }).fromTo(
    inSelector,
    { x: 30, opacity: 0 },
    { x: 0, opacity: 1, duration: 0.35, ease: 'power2.out', clearProps: 'transform,opacity' },
    '-=0.05',
  )
  return tl
}

/**
 * Staggered card reveal (grid).
 */
export function animateCardGrid(selector: string) {
  gsap.from(selector, {
    y: 20,
    opacity: 0,
    duration: 0.45,
    stagger: {
      each: 0.08,
      from: 'start',
    },
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
}

/**
 * Pulse glow on a logo / icon element.
 */
export function animateLogoPulse(selector: string) {
  gsap.from(selector, {
    scale: 0.8,
    opacity: 0,
    duration: 0.7,
    ease: 'elastic.out(1, 0.5)',
    clearProps: 'transform,opacity',
  })
}
