/** Whether nothing on that `canvas` is to go on moving by itself, as in How to play. */
export const isStillWanted = (canvas) => matchMedia('(prefers-reduced-motion: reduce)').matches || Boolean(canvas.closest('.shows'));
