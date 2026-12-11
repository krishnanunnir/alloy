/**
 * Alloy HTML fragment -> equivalent Alloy JSX source, so HTML presets, .vwgt imports and AI output
 * open in the JSX-only Studio editor. Browser-only (parses with <template>).
 */

// JSX text cannot hold these raw; JSX string attributes decode entities, so & and quotes get {"..."} too.
const SAFE_TEXT = /^[^{}<>&]*$/;
const SAFE_ATTR = /^[^"&\n]*$/;

function textToJsx(text: string): string {
  // {{ path | filter }} -> {expr("path | filter")}
  return text
    .split(/(\{\{[\s\S]*?\}\})/)
    .map((part, i) => {
      if (i % 2) return `{expr(${JSON.stringify(part.slice(2, -2).trim())})}`;
      return SAFE_TEXT.test(part) ? part : `{${JSON.stringify(part)}}`;
    })
    .join('');
}

function attrsToJsx(el: Element): string {
  return [...el.attributes]
    .map(({ name, value }) => {
      const key = name === 'class' ? 'className' : name;
      if (!/^[A-Za-z_][\w-]*$/.test(key)) return ` {...${JSON.stringify({ [key]: value })}}`;
      return SAFE_ATTR.test(value) ? ` ${key}="${value}"` : ` ${key}={${JSON.stringify(value)}}`;
    })
    .join('');
}

function isMeaningful(n: ChildNode): boolean {
  return n.nodeType === 1 || (n.nodeType === 3 && /\S/.test(n.textContent || ''));
}

function emit(open: string, close: string, parent: ParentNode, oneLine: boolean, indent: string): string {
  const kids = [...parent.childNodes].filter((n) => n.nodeType === 1 || n.nodeType === 3);
  if (!kids.some(isMeaningful)) return open.replace(/>$/, ' />');

  // Markup the author wrote on one line stays on one line; JSX keeps same-line spacing verbatim.
  if (oneLine) {
    return open + kids.map((n) => (n.nodeType === 1 ? element(n as Element, indent) : textToJsx((n.textContent || '').replace(/\s+/g, ' ')))).join('') + close;
  }

  const inner = indent + '  ';
  const lines: string[] = [];
  kids.forEach((n, i) => {
    if (n.nodeType === 1) {
      lines.push(inner + element(n as Element, inner));
      return;
    }
    const raw = n.textContent || '';
    const t = raw.replace(/\s+/g, ' ').trim();
    const hasPrev = i > 0;
    const hasNext = i < kids.length - 1;
    // shortcut: whitespace spanning a newline between elements is dropped (JSX semantics); it only
    // rendered as a space in inline flow, which widget markup does not rely on.
    if (!t) {
      if (!raw.includes('\n') && hasPrev && hasNext) lines.push(inner + '{" "}');
      return;
    }
    const pre = hasPrev && /^\s/.test(raw) ? '{" "}' : '';
    const post = hasNext && /\s$/.test(raw) ? '{" "}' : '';
    lines.push(inner + pre + textToJsx(t) + post);
  });
  return `${open}\n${lines.join('\n')}\n${indent}${close}`;
}

function element(el: Element, indent: string): string {
  const tag = el.localName;
  return emit(`<${tag}${attrsToJsx(el)}>`, `</${tag}>`, el, !el.innerHTML.includes('\n'), indent);
}

export function htmlToJsx(html: string): string {
  const tpl = document.createElement('template');
  tpl.innerHTML = html.trim();
  const roots = [...tpl.content.childNodes].filter(isMeaningful);
  const indent = '    ';
  const body = !roots.length
    ? '<></>'
    : roots.length === 1 && roots[0].nodeType === 1
      ? element(roots[0] as Element, indent)
      : emit('<>', '</>', tpl.content, false, indent);
  return `export default function MyWidget() {\n  return (\n${indent}${body}\n  );\n}\n`;
}
