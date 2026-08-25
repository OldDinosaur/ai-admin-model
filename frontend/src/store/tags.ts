import { defineStore } from 'pinia'
import type { RouteLocationNormalized } from 'vue-router'

export interface TagView {
  path: string
  fullPath: string
  name: string
  title: string
  i18nKey?: string
  affix?: boolean
}

export const useTagsStore = defineStore('tags', {
  state: () => ({
    visited: [] as TagView[]
  }),
  actions: {
    addView(route: RouteLocationNormalized) {
      if (route.meta?.hidden) return
      if (this.visited.some((v) => v.path === route.path)) return
      this.visited.push({
        path: route.path,
        fullPath: route.fullPath,
        name: (route.name as string) || route.path,
        title: (route.meta?.title as string) || (route.name as string) || route.path,
        i18nKey: route.meta?.i18nKey as string | undefined,
        affix: route.meta?.affix as boolean | undefined
      })
    },
    removeView(path: string): TagView[] {
      const idx = this.visited.findIndex((v) => v.path === path)
      if (idx > -1 && !this.visited[idx].affix) {
        this.visited.splice(idx, 1)
      }
      return this.visited
    },
    removeOthers(path: string) {
      this.visited = this.visited.filter((v) => v.affix || v.path === path)
    },
    removeAll() {
      this.visited = this.visited.filter((v) => v.affix)
    }
  }
})
