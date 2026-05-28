type FocusableElement = {
  el: HTMLElement
  row: number
  col: number
}

class FocusRegistry {
  private items: FocusableElement[] = []
  private activeRow = 0
  private activeCol = 0

  register(el: HTMLElement, row: number, col: number) {
    this.items = this.items.filter(i => i.el !== el)
    this.items.push({ el, row, col })
    this.items.sort((a, b) => a.row !== b.row ? a.row - b.row : a.col - b.col)
  }

  unregister(el: HTMLElement) {
    this.items = this.items.filter(i => i.el !== el)
  }

  private get current() {
    return this.items.find(i => i.row === this.activeRow && i.col === this.activeCol)
  }

  private rowItems(row: number) {
    return this.items.filter(i => i.row === row)
  }

  private rows() {
    return [...new Set(this.items.map(i => i.row))].sort((a, b) => a - b)
  }

  focusCurrent() {
    this.current?.el.focus({ preventScroll: false })
  }

  moveDown() {
    const allRows = this.rows()
    const idx = allRows.indexOf(this.activeRow)
    if (idx < allRows.length - 1) {
      this.activeRow = allRows[idx + 1]
      const cols = this.rowItems(this.activeRow).map(i => i.col)
      this.activeCol = cols.reduce((prev, cur) =>
        Math.abs(cur - this.activeCol) < Math.abs(prev - this.activeCol) ? cur : prev, cols[0])
      this.focusCurrent()
      return true
    }
    return false
  }

  moveUp() {
    const allRows = this.rows()
    const idx = allRows.indexOf(this.activeRow)
    if (idx > 0) {
      this.activeRow = allRows[idx - 1]
      const cols = this.rowItems(this.activeRow).map(i => i.col)
      this.activeCol = cols.reduce((prev, cur) =>
        Math.abs(cur - this.activeCol) < Math.abs(prev - this.activeCol) ? cur : prev, cols[0])
      this.focusCurrent()
      return true
    }
    return false
  }

  moveRight() {
    const cols = this.rowItems(this.activeRow).map(i => i.col).filter(c => c > this.activeCol)
    if (cols.length > 0) {
      this.activeCol = Math.min(...cols)
      this.focusCurrent()
      return true
    }
    return false
  }

  moveLeft() {
    const cols = this.rowItems(this.activeRow).map(i => i.col).filter(c => c < this.activeCol)
    if (cols.length > 0) {
      this.activeCol = Math.max(...cols)
      this.focusCurrent()
      return true
    }
    return false
  }

  setActive(el: HTMLElement) {
    const item = this.items.find(i => i.el === el)
    if (item) {
      this.activeRow = item.row
      this.activeCol = item.col
    }
  }

  clear() {
    this.items = []
    this.activeRow = 0
    this.activeCol = 0
  }
}

export const focusRegistry = new FocusRegistry()
