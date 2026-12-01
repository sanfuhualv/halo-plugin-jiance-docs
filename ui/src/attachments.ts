import type { Attachment } from "@halo-dev/api-client";
import { request } from "./model";
let groupPromise: Promise<string> | undefined;
async function ensureGroup() {
  const groups = await request<{
    items: { metadata: { name: string }; spec: { displayName: string } }[];
  }>("/apis/storage.halo.run/v1alpha1/groups");
  const found = groups.items.find((g) => g.spec.displayName === "简册");
  if (found) return found.metadata.name;
  try {
    const group = await request<{ metadata: { name: string } }>(
      "/apis/storage.halo.run/v1alpha1/groups",
      "POST",
      {
        apiVersion: "storage.halo.run/v1alpha1",
        kind: "Group",
        metadata: { name: "jiance-docs" },
        spec: { displayName: "简册" },
      },
    );
    return group.metadata.name;
  } catch (cause) {
    const group = await request<{ spec: { displayName: string } }>(
      "/apis/storage.halo.run/v1alpha1/groups/jiance-docs",
    );
    if (group.spec.displayName !== "简册") throw cause;
    return "jiance-docs";
  }
}
export async function uploadAttachment(file: File): Promise<Attachment> {
  if (!file.type.startsWith("image/")) throw new Error("请选择图片文件");
  if (file.size > 20 * 1024 * 1024) throw new Error("图片不能超过 20 MB");
  const groupName = await (groupPromise ||= ensureGroup().catch((error) => {
    groupPromise = undefined;
    throw error;
  }));
  const policies = await request<{ items: { metadata: { name: string } }[] }>(
    "/apis/storage.halo.run/v1alpha1/policies",
  );
  const policy =
    policies.items.find((p) => p.metadata.name === "default-policy") ||
    policies.items[0];
  if (!policy) throw new Error("请先在 Halo 附件中配置存储策略");
  const data = new FormData();
  data.append("file", file);
  data.append("policyName", policy.metadata.name);
  data.append("groupName", groupName);
  const response = await fetch(
    "/apis/api.console.halo.run/v1alpha1/attachments/upload",
    { method: "POST", body: data, credentials: "same-origin" },
  );
  if (!response.ok)
    throw new Error("Halo 附件上传失败（" + response.status + "）");
  const attachment: Attachment = await response.json();
  if (!attachment.status?.permalink)
    throw new Error("附件尚未生成访问地址，请在 Halo 附件中检查");
  return attachment;
}
