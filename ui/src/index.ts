import { definePlugin } from "@halo-dev/ui-shared";
import { h, markRaw } from "vue";
const BookIcon = markRaw({
  render: () =>
    h(
      "svg",
      {
        viewBox: "0 0 24 24",
        width: "1.2em",
        height: "1.2em",
        fill: "none",
        stroke: "currentColor",
        "stroke-width": 1.7,
        "stroke-linecap": "round",
        "stroke-linejoin": "round",
        "aria-hidden": "true",
      },
      [
        h("path", {
          d: "M12 6c-3-2-6-2-10-1v14c4-1 7-1 10 1 3-2 6-2 10-1V5c-4-1-7-1-10 1Zm0 0v14",
        }),
      ],
    ),
});
export default definePlugin({
  routes: [
    {
      parentName: "Root",
      route: {
        path: "/docs",
        name: "JianceDocs",
        component: () => import("./Workspace.vue"),
        meta: {
          title: "简册文档",
          permissions: ["*"],
          menu: {
            name: "简册文档",
            group: "content",
            icon: BookIcon,
            priority: 25,
          },
        },
      },
    },
  ],
});
