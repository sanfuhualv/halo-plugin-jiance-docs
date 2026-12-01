import { flatten } from "./model.ts";

export interface Chapter {
  id: string;
  title: string;
  parentId: string;
  order: number;
  slug?: string;
  published?: boolean;
}
export interface ChapterNode extends Chapter {
  children: ChapterNode[];
}

export function chapterForest(items: Chapter[]): ChapterNode[] {
  const ordered = flatten(items);
  const nodes = new Map(
    ordered.map((item) => [item.id, { ...item, children: [] } as ChapterNode]),
  );
  const roots: ChapterNode[] = [];
  for (const item of ordered) {
    const node = nodes.get(item.id)!;
    const parent = nodes.get(item.parentId);
    if (parent) parent.children.push(node);
    else roots.push(node);
  }
  return roots;
}

export function matchingChapters(items: Chapter[], query: string): Set<string> {
  const needle = query.trim().toLocaleLowerCase();
  if (!needle) return new Set(items.map((item) => item.id));
  const lookup = new Map(items.map((item) => [item.id, item]));
  const matches = new Set<string>();
  for (const item of items) {
    if (!item.title.toLocaleLowerCase().includes(needle)) continue;
    let cursor: Chapter | undefined = item;
    while (cursor && !matches.has(cursor.id)) {
      matches.add(cursor.id);
      cursor = lookup.get(cursor.parentId);
    }
  }
  return matches;
}

export function ancestorIds(items: Chapter[], selected: string): string[] {
  const lookup = new Map(items.map((item) => [item.id, item]));
  const result: string[] = [];
  const seen = new Set<string>([selected]);
  let cursor = lookup.get(selected)?.parentId;
  while (cursor && !seen.has(cursor)) {
    seen.add(cursor);
    if (!lookup.has(cursor)) break;
    result.push(cursor);
    cursor = lookup.get(cursor)?.parentId;
  }
  return result;
}
