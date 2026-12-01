export interface HaloMenuItem {
  metadata: { name: string };
  status: { displayName: string; href: string };
  spec: { target?: string };
  children?: HaloMenuItem[];
}

export function menuHref(value: string): string {
  try {
    const url = new URL(value, window.location.origin);
    return ['http:', 'https:', 'mailto:', 'tel:'].includes(url.protocol) ? value : '/';
  } catch {
    return '/';
  }
}
