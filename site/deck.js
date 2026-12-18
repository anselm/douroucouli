// Slide navigation: arrow keys, the two buttons, a swipe, and a number in the address (#3) so a link opens on a slide.
const slides = [...document.querySelectorAll('.slide')]
const count = document.getElementById('count')
let at = 0
function show(n, push = true) {
  at = Math.max(0, Math.min(slides.length - 1, n))
  slides.forEach((s, i) => s.classList.toggle('on', i === at))
  count.textContent = `${at + 1} / ${slides.length}`
  if (push) history.replaceState(null, '', '#' + (at + 1))
  window.scrollTo(0, 0)
}
const fromHash = () => (parseInt(location.hash.slice(1), 10) || 1) - 1
document.getElementById('prev').onclick = () => show(at - 1)
document.getElementById('next').onclick = () => show(at + 1)
addEventListener('keydown', e => {
  if (['ArrowRight', 'PageDown', ' '].includes(e.key)) { e.preventDefault(); show(at + 1) }
  if (['ArrowLeft', 'PageUp'].includes(e.key)) { e.preventDefault(); show(at - 1) }
  if (e.key === 'Home') show(0)
  if (e.key === 'End') show(slides.length - 1)
})
let x0 = null
addEventListener('touchstart', e => { x0 = e.touches[0].clientX }, { passive: true })
addEventListener('touchend', e => { if (x0 === null) return; const dx = e.changedTouches[0].clientX - x0; x0 = null; if (Math.abs(dx) > 60) show(at + (dx < 0 ? 1 : -1)) }, { passive: true })
addEventListener('hashchange', () => show(fromHash(), false))
document.body.style.overflow = 'auto'            // a slide taller than a small screen can still be scrolled
show(fromHash(), false)
