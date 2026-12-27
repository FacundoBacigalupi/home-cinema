/**
 * On a TV the on-screen keyboard opens whenever a text box gets the focus, which makes it
 * impossible to move past one with the arrows. A box reached that way stays read-only until OK.
 */
const TEXT_TYPES = ['text', 'password', 'search', 'email', 'url', 'number']

export function isTextBox(el: Element | null): el is HTMLInputElement {
  return !!el && el.tagName === 'INPUT' && TEXT_TYPES.indexOf((el as HTMLInputElement).type) >= 0
}

export function focusQuietly(el: HTMLElement) {
  if (isTextBox(el)) {
    el.readOnly = true
    const restore = () => { el.readOnly = false; el.removeEventListener('blur', restore) }
    el.addEventListener('blur', restore)
  }
  el.focus()
}

/** OK or a click on a quiet box: it takes text again and the keyboard may open. */
export function openKeyboard(el: HTMLInputElement) {
  el.blur()
  el.readOnly = false
  el.focus()
}
