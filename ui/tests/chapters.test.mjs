import { test } from "node:test";
import assert from "node:assert/strict";
import {
  chapterForest,
  matchingChapters,
  ancestorIds,
} from "../src/chapters.ts";

const items = [
  { id: "nested", parentId: "child", order: 10, title: "环境变量" },
  { id: "second", parentId: "", order: 20, title: "参考手册" },
  { id: "child", parentId: "root", order: 10, title: "安装部署" },
  { id: "root", parentId: "", order: 10, title: "使用教程" },
  { id: "sibling", parentId: "root", order: 20, title: "常见问题" },
];
test("builds sorted roots and three levels from unordered pages", () => {
  const tree = chapterForest(items);
  assert.deepEqual(
    tree.map((item) => item.id),
    ["root", "second"],
  );
  assert.deepEqual(
    tree[0].children.map((item) => item.id),
    ["child", "sibling"],
  );
  assert.equal(tree[0].children[0].children[0].id, "nested");
});
test("keeps parent context when a nested search result matches", () => {
  assert.deepEqual([...matchingChapters(items, "环境")].sort(), [
    "child",
    "nested",
    "root",
  ]);
  assert.equal(matchingChapters(items, "不存在").size, 0);
  assert.equal(matchingChapters(items, " ").size, items.length);
});
test("finds ancestors that must expand for a direct child URL", () => {
  assert.deepEqual(ancestorIds(items, "nested"), ["child", "root"]);
  assert.deepEqual(ancestorIds(items, "root"), []);
});
test("promotes published children when their parent is unavailable", () => {
  const tree = chapterForest([
    { id: "orphan", title: "子文档", parentId: "unpublished", order: 0 },
  ]);
  assert.equal(tree[0].id, "orphan");
});
test("does not loop forever on an invalid ancestor graph", () => {
  const cyclic = [
    { id: "a", title: "A", parentId: "b", order: 0 },
    { id: "b", title: "B", parentId: "a", order: 0 },
  ];
  assert.deepEqual(ancestorIds(cyclic, "a"), ["b"]);
});
