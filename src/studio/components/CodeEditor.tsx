import React, { forwardRef, useEffect, useImperativeHandle, useRef } from 'react';
import {
  autocompletion,
  closeBrackets,
  closeBracketsKeymap,
  completionKeymap,
  type Completion,
  type CompletionContext,
} from '@codemirror/autocomplete';
import { defaultKeymap, history, historyKeymap, indentWithTab } from '@codemirror/commands';
import { css as cssLang } from '@codemirror/lang-css';
import { javascript } from '@codemirror/lang-javascript';
import {
  HighlightStyle,
  bracketMatching,
  foldGutter,
  foldKeymap,
  indentOnInput,
  syntaxHighlighting,
} from '@codemirror/language';
import { lintGutter, setDiagnostics, type Diagnostic } from '@codemirror/lint';
import { highlightSelectionMatches, searchKeymap } from '@codemirror/search';
import { Compartment, EditorState } from '@codemirror/state';
import {
  EditorView,
  drawSelection,
  dropCursor,
  highlightActiveLine,
  highlightActiveLineGutter,
  keymap,
  lineNumbers,
} from '@codemirror/view';
import { tags as t } from '@lezer/highlight';
import type { JsxCompileDiagnostic } from '../../engine/index.ts';
import type { EditorTab } from '../hooks/useAlloyStudio.ts';

export interface CodeEditorHandle {
  insertSnippet: (text: string) => void;
  focus: () => void;
}

interface CodeEditorProps {
  value: string;
  language: EditorTab;
  diagnostics?: JsxCompileDiagnostic[];
  errorMessage?: string | null;
  onChange: (value: string) => void;
  onSave?: () => void;
}

const ALLOY_TAG_COMPLETIONS: Completion[] = [
  { label: 'Widget', type: 'class', detail: 'Root 100%×100% widget wrapper', apply: 'Widget className="flex flex-col p-4 rounded-3xl bg-white border border-stone-200">\n  \n</Widget>' },
  { label: 'Clock', type: 'class', detail: 'Analog clock (live hands)', apply: 'Clock kind="braun" live showSec className="size-28" />' },
  { label: 'Progress', type: 'class', detail: 'ring | arc | linear | seg_bar | dots', apply: 'Progress value="$bi(level)$" kind="ring" thickness={5} fill="#D44B1A" className="size-10" />' },
  { label: 'Chart', type: 'class', detail: 'area | line | bar chart', apply: 'Chart source="weather.hourly_temp" kind="area" className="w-full h-10 text-orange-600" />' },
  { label: 'Each', type: 'class', detail: 'Repeater / scrollable list', apply: 'Each from="api.hn.items" as="item" limit={6} scroll gap={6}>\n  <div className="text-xs">{expr("item.title")}</div>\n</Each>' },
  { label: 'Pager', type: 'class', detail: 'Multi-face tap or auto pager', apply: 'Pager mode="manual" transition="flip" touch="pager:next">\n  <Page>Face 1</Page>\n  <Page>Face 2</Page>\n</Pager>' },
  { label: 'Page', type: 'class', detail: 'Single page inside <Pager>', apply: 'Page></Page>' },
  { label: 'Heatmap', type: 'class', detail: 'Contribution grid', apply: 'Heatmap source="habit" cols={12} rows={7} className="w-48 h-20" />' },
  { label: 'Qr', type: 'class', detail: 'Native QR code', apply: 'Qr value="https://vulcanlauncher.dev" className="size-20" />' },
  { label: 'Timer', type: 'class', detail: 'Live countdown timer', apply: 'Timer id="focus" format="Focus %s" touch="timer_toggle:focus:25" />' },
  { label: 'Shader', type: 'class', detail: 'Live wallpaper shader', apply: 'Shader kind="aurora" speed={1} className="w-full h-full" />' },
  { label: 'Icon', type: 'class', detail: 'Vector symbol icon', apply: 'Icon name="sun" className="size-5 text-orange-600" />' },
  { label: 'Visualizer', type: 'class', detail: 'Audio bars visualizer', apply: 'Visualizer bars={12} className="w-full h-8 text-orange-600" />' },
  { label: 'Calendar', type: 'class', detail: 'Month calendar grid', apply: 'Calendar className="w-full h-36" />' },
  { label: 'Shape', type: 'class', detail: 'Geometric shape', apply: 'Shape kind="pill" className="w-16 h-6 bg-orange-600" />' },
  { label: 'Global', type: 'class', detail: 'Customize knob on Studio & phone', apply: 'Global name="accent" value="#D44B1A" type="color" label="Accent" />' },
  { label: 'Api', type: 'class', detail: 'REST API connection blueprint', apply: 'Api id="github" name="GitHub" url="https://api.github.com/repos/krishnanunnir/vulcan-launcher" />' },
  { label: 'Flow', type: 'class', detail: 'Event trigger flow', apply: 'Flow id="plug" on="$bi(charging)$" if="$bi(charging)=1$" do="set_global:mode:charging" />' },
];

const ALLOY_PROP_COMPLETIONS: Completion[] = [
  { label: 'className', type: 'property', detail: 'Tailwind utility classes', apply: 'className=""' },
  { label: 'touch', type: 'property', detail: 'Tap action (e.g. open_clock)', apply: 'touch=""' },
  { label: 'haptic', type: 'property', detail: 'Haptic tick on tap', apply: 'haptic="tick"' },
  { label: 'blurBehind', type: 'property', detail: 'Intra-widget glass blur', apply: 'blurBehind={12}' },
  { label: 'texture', type: 'property', detail: 'grain | dots | grid | hatch', apply: 'texture="grain"' },
  { label: 'textureAlpha', type: 'property', detail: 'Texture opacity 0..1', apply: 'textureAlpha={0.07}' },
  { label: 'fit', type: 'property', detail: 'Auto-fit text inside box' },
  { label: 'maxLines', type: 'property', detail: 'Clamp text lines', apply: 'maxLines={2}' },
  { label: 'when', type: 'property', detail: 'Size filter (wide, large, !compact)', apply: 'when="wide,large"' },
  { label: 'vis', type: 'property', detail: 'Dynamic formula visibility', apply: 'vis="$if(gv(show), 1, 0)$"' },
  { label: 'rot', type: 'property', detail: 'Dynamic rotation degrees', apply: 'rot="$df(s) * 6$"' },
  { label: 'colorExpr', type: 'property', detail: 'Dynamic text/fill color', apply: 'colorExpr="$gv(accent)$"' },
  { label: 'bgExpr', type: 'property', detail: 'Dynamic background color', apply: 'bgExpr="$gv(accent)$"' },
  { label: 'opacityExpr', type: 'property', detail: 'Dynamic opacity 0..100', apply: 'opacityExpr="85"' },
  { label: 'arc', type: 'property', detail: 'Curved arc text radius (dp)', apply: 'arc={90}' },
];

const ALLOY_FORMULA_COMPLETIONS: Completion[] = [
  { label: 'df("HH:mm")', type: 'function', detail: '24h clock time' },
  { label: 'df("h:mm a")', type: 'function', detail: '12h clock time' },
  { label: 'df("EEE, MMM d")', type: 'function', detail: 'Short date (Sun, Dec 13)' },
  { label: 'df("EEEE")', type: 'function', detail: 'Full weekday name' },
  { label: 'wi(temp)', type: 'function', detail: 'Current temperature' },
  { label: 'wi(cond)', type: 'function', detail: 'Weather condition text' },
  { label: 'wi(feels)', type: 'function', detail: 'Feels-like temperature' },
  { label: 'wi(hum)', type: 'function', detail: 'Humidity %' },
  { label: 'li(city)', type: 'function', detail: 'Current city name' },
  { label: 'bi(level)', type: 'function', detail: 'Battery percentage (0–100)' },
  { label: 'bi(charging)', type: 'function', detail: '1 if charging, else 0' },
  { label: 'mi(title)', type: 'function', detail: 'Now playing track title' },
  { label: 'mi(artist)', type: 'function', detail: 'Now playing artist' },
  { label: 'mi(state)', type: 'function', detail: 'PLAYING | PAUSED' },
  { label: 'ci(title, 0)', type: 'function', detail: 'Next calendar event title' },
  { label: 'ci(start, 0)', type: 'function', detail: 'Next calendar event start time' },
  { label: 'ni(count)', type: 'function', detail: 'Unread notifications count' },
  { label: 'gv(accent)', type: 'function', detail: 'Read Quick Global variable' },
  { label: 'api("github", "stargazers_count")', type: 'function', detail: 'Read connected API JSON field' },
  { label: 'if(bi(level)<20, "#C8281D", "#168053")', type: 'function', detail: 'Conditional formula' },
];

const TAILWIND_CLASS_COMPLETIONS: Completion[] = [
  'flex', 'flex-col', 'flex-row', 'grid', 'grid-cols-2', 'grid-cols-3', 'relative', 'absolute', 'inset-0',
  'items-center', 'items-start', 'items-end', 'justify-between', 'justify-center', 'justify-end',
  'gap-1', 'gap-2', 'gap-3', 'gap-4', 'p-2', 'p-3', 'p-4', 'p-5', 'px-3', 'px-4', 'py-2', 'py-3',
  'w-full', 'h-full', 'flex-1', 'min-w-0', 'overflow-hidden', 'truncate',
  'rounded-lg', 'rounded-xl', 'rounded-2xl', 'rounded-3xl', 'rounded-full',
  'border', 'border-stone-200', 'bg-white', 'bg-stone-50', 'bg-stone-900',
  'text-stone-900', 'text-stone-500', 'text-white',
  'font-serif', 'font-sans', 'font-mono', 'font-medium', 'font-semibold', 'font-bold',
  'text-[10px]', 'text-xs', 'text-sm', 'text-base', 'text-lg', 'text-xl', 'text-2xl', 'text-3xl', 'text-4xl',
  'uppercase', 'tracking-wider', 'tracking-widest', 'leading-none', 'leading-tight', 'tabular-nums',
  'opacity-60', 'opacity-80', 'size-4', 'size-6', 'size-8', 'size-10', 'size-12', 'size-20', 'size-28',
].map((cls) => ({ label: cls, type: 'keyword', detail: 'utility' }));

function alloyCompletionSource(context: CompletionContext) {
  const line = context.state.doc.lineAt(context.pos);
  const before = line.text.slice(0, context.pos - line.from);

  const clsMatch = before.match(/className\s*=\s*["'][^"']*$/);
  if (clsMatch) {
    const word = context.matchBefore(/[\w-[\]/.:]+/);
    if (!word && !context.explicit) return null;
    return {
      from: word ? word.from : context.pos,
      options: TAILWIND_CLASS_COMPLETIONS,
      validFor: /^[\w-[\]/.:]*$/,
    };
  }

  const tagMatch = before.match(/<([A-Za-z]*)$/);
  if (tagMatch) {
    return {
      from: context.pos - tagMatch[1].length,
      options: ALLOY_TAG_COMPLETIONS,
      validFor: /^[A-Za-z]*$/,
    };
  }

  const formulaMatch = before.match(/(?:f\(\s*['"]|\$)([a-zA-Z_][\w()'",.\s]*)$/);
  if (formulaMatch) {
    const token = context.matchBefore(/[a-zA-Z_]+/);
    return {
      from: token ? token.from : context.pos,
      options: ALLOY_FORMULA_COMPLETIONS,
      validFor: /^[a-zA-Z_]*$/,
    };
  }

  const inOpenTag = /<[A-Za-z][\w]*\s+[^>]*$/.test(before);
  if (inOpenTag) {
    const word = context.matchBefore(/[a-zA-Z]+/);
    if (!word && !context.explicit) return null;
    return {
      from: word ? word.from : context.pos,
      options: ALLOY_PROP_COMPLETIONS,
      validFor: /^[a-zA-Z]*$/,
    };
  }

  return null;
}

// High-contrast crisp daylight syntax palette (JetBrains Mono on pure white)
const studioHighlightStyle = HighlightStyle.define([
  { tag: [t.keyword, t.operatorKeyword, t.modifier], color: '#5B43D6', fontWeight: '500' },
  { tag: [t.tagName, t.typeName, t.className], color: '#C2410C', fontWeight: '500' },
  { tag: [t.attributeName, t.propertyName], color: '#6D28D9' },
  { tag: [t.string, t.special(t.string), t.attributeValue], color: '#0B7A5C' },
  { tag: [t.number, t.bool, t.null, t.atom], color: '#B45309' },
  { tag: [t.function(t.variableName), t.function(t.propertyName)], color: '#1D4ED8', fontWeight: '500' },
  { tag: [t.comment, t.lineComment, t.blockComment], color: '#909088', fontStyle: 'italic' },
  { tag: [t.angleBracket, t.punctuation, t.brace, t.squareBracket, t.paren], color: '#8A8A82' },
  { tag: [t.operator], color: '#5B43D6' },
  { tag: [t.variableName], color: '#141413' },
]);

const studioTheme = EditorView.theme(
  {
    '&': {
      height: '100%',
      backgroundColor: '#FFFFFF',
      color: '#141413',
      fontFamily: '"JetBrains Mono", ui-monospace, "SF Mono", SFMono-Regular, Menlo, monospace',
      fontSize: '12.5px',
    },
    '&.cm-focused': {
      outline: 'none',
    },
    '.cm-scroller': {
      overflow: 'auto',
      lineHeight: '1.7',
      fontFamily: 'inherit',
    },
    '.cm-content': {
      padding: '14px 0 36px',
      caretColor: '#D44B1A',
    },
    '.cm-line': {
      padding: '0 16px 0 12px',
    },
    '.cm-gutters': {
      backgroundColor: '#FFFFFF',
      color: '#B9B9B2',
      borderRight: '1px solid #F0F0EC',
      minWidth: '42px',
      fontSize: '11px',
      fontVariantNumeric: 'tabular-nums',
    },
    '.cm-gutterElement': {
      padding: '0 8px 0 8px',
    },
    '.cm-activeLineGutter': {
      backgroundColor: '#F7F7F5',
      color: '#52524D',
      fontWeight: '600',
    },
    '.cm-activeLine': {
      backgroundColor: 'rgba(244, 244, 242, 0.55)',
    },
    '.cm-selectionBackground, ::selection': {
      backgroundColor: '#FDE4D7 !important',
    },
    '.cm-cursor, .cm-dropCursor': {
      borderLeftColor: '#D44B1A',
      borderLeftWidth: '2px',
    },
    '.cm-matchingBracket': {
      backgroundColor: 'rgba(212, 75, 26, 0.12)',
      outline: '1px solid rgba(212, 75, 26, 0.35)',
      borderRadius: '2px',
    },
    '.cm-tooltip': {
      border: '1px solid #E3E3DE',
      backgroundColor: '#FFFFFF',
      borderRadius: '10px',
      boxShadow: '0 14px 32px -12px rgba(20, 20, 19, 0.2)',
      overflow: 'hidden',
      fontFamily: '"Inter", -apple-system, BlinkMacSystemFont, sans-serif',
    },
    '.cm-tooltip-autocomplete > ul': {
      fontFamily: '"JetBrains Mono", ui-monospace, monospace',
      fontSize: '11.5px',
      maxHeight: '240px',
    },
    '.cm-tooltip-autocomplete > ul > li': {
      padding: '5px 10px',
      color: '#141413',
    },
    '.cm-tooltip-autocomplete > ul > li[aria-selected]': {
      backgroundColor: '#FFF1EB',
      color: '#D44B1A',
    },
    '.cm-completionDetail': {
      fontFamily: '"Inter", sans-serif',
      fontSize: '11px',
      color: '#6C6C66',
      marginLeft: '10px',
      fontStyle: 'normal',
    },
    '.cm-diagnostic-error': {
      border: '1px solid #FECACA',
      backgroundColor: '#FEF2F2',
      color: '#991B1B',
      padding: '6px 10px',
      borderRadius: '8px',
      fontSize: '12px',
    },
    '.cm-diagnostic-warning': {
      border: '1px solid #FDE68A',
      backgroundColor: '#FFFBEB',
      color: '#92400E',
      padding: '6px 10px',
      borderRadius: '8px',
      fontSize: '12px',
    },
    '.cm-panels': {
      backgroundColor: '#F9F9F7',
      color: '#141413',
      borderColor: '#E3E3DE',
    },
    '.cm-searchMatch': {
      backgroundColor: '#FDE6C4',
      outline: '1px solid #F5C3AE',
    },
    '.cm-searchMatch.cm-searchMatch-selected': {
      backgroundColor: '#F59E0B',
      color: '#141413',
    },
  },
  { dark: false },
);

function getLanguageExtension(lang: EditorTab) {
  if (lang === 'css') return cssLang();
  return javascript({ jsx: true, typescript: true });
}

function parseErrorLineCol(msg: string): { line: number; col: number } | null {
  const m1 = /\((\d+):(\d+)\)/.exec(msg);
  if (m1) return { line: Number(m1[1]), col: Number(m1[2]) };
  const m2 = /line\s+(\d+)(?:[^\d]+col(?:umn)?\s+(\d+))?/i.exec(msg);
  if (m2) return { line: Number(m2[1]), col: Number(m2[2] || 1) };
  return null;
}

// Smart JSX insertion: if cursor is at start of file or outside <Widget>, place inside <Widget> cleanly
function computeSmartInsert(
  docText: string,
  from: number,
  to: number,
  snippet: string,
  language: EditorTab,
): { from: number; to: number; insert: string } {
  if (language !== 'jsx') return { from, to, insert: snippet };
  const openMatch = /<Widget\b[^>]*>/.exec(docText);
  const closeIdx = docText.lastIndexOf('</Widget>');
  if (!openMatch || closeIdx < 0) return { from, to, insert: snippet };
  const openEnd = openMatch.index + openMatch[0].length;
  const cursorInsideWidget = from >= openEnd && to <= closeIdx;

  // Put <Global> and <Api> at the top inside <Widget> if cursor isn't inside <Widget>
  if (!cursorInsideWidget) {
    const isMetaTag = /^\s*<(Global|Api|Flow)\b/.test(snippet);
    if (isMetaTag) {
      const insert = `\n      ${snippet.trim()}`;
      return { from: openEnd, to: openEnd, insert };
    }
    const indented = snippet
      .trim()
      .split('\n')
      .map((line) => `      ${line}`)
      .join('\n');
    // Insert on its own line right before </Widget>
    const beforeClose = docText.slice(0, closeIdx);
    const lineStart = beforeClose.lastIndexOf('\n') + 1;
    const insert = `${indented}\n`;
    return { from: lineStart, to: lineStart, insert };
  }

  return { from, to, insert: snippet };
}

export const CodeEditor = forwardRef<CodeEditorHandle, CodeEditorProps>(
  ({ value, language, diagnostics = [], errorMessage = null, onChange, onSave }, ref) => {
    const hostRef = useRef<HTMLDivElement | null>(null);
    const viewRef = useRef<EditorView | null>(null);
    const langCompRef = useRef(new Compartment());
    const langRef = useRef<EditorTab>(language);
    const onChangeRef = useRef(onChange);
    const onSaveRef = useRef(onSave);
    const suppressNextChangeRef = useRef(false);

    langRef.current = language;
    onChangeRef.current = onChange;
    onSaveRef.current = onSave;

    useImperativeHandle(ref, () => ({
      insertSnippet(text: string) {
        const view = viewRef.current;
        if (!view) return;
        const { from, to } = view.state.selection.main;
        const docText = view.state.doc.toString();
        const change = computeSmartInsert(docText, from, to, text, langRef.current);
        view.dispatch({
          changes: change,
          selection: { anchor: change.from + change.insert.length },
          scrollIntoView: true,
        });
        view.focus();
      },
      focus() {
        viewRef.current?.focus();
      },
    }));

    useEffect(() => {
      const host = hostRef.current;
      if (!host) return;

      const state = EditorState.create({
        doc: value,
        extensions: [
          lineNumbers(),
          highlightActiveLineGutter(),
          highlightActiveLine(),
          history(),
          foldGutter(),
          drawSelection(),
          dropCursor(),
          indentOnInput(),
          bracketMatching(),
          closeBrackets(),
          highlightSelectionMatches(),
          lintGutter(),
          EditorView.lineWrapping,
          syntaxHighlighting(studioHighlightStyle, { fallback: true }),
          studioTheme,
          autocompletion({
            override: [alloyCompletionSource],
            activateOnTyping: true,
            maxRenderedOptions: 20,
          }),
          langCompRef.current.of(getLanguageExtension(language)),
          keymap.of([
            {
              key: 'Mod-s',
              run: () => {
                onSaveRef.current?.();
                return true;
              },
            },
            indentWithTab,
            ...closeBracketsKeymap,
            ...defaultKeymap,
            ...searchKeymap,
            ...historyKeymap,
            ...foldKeymap,
            ...completionKeymap,
          ]),
          EditorView.updateListener.of((update) => {
            if (update.docChanged && !suppressNextChangeRef.current) {
              onChangeRef.current(update.state.doc.toString());
            }
          }),
        ],
      });

      const view = new EditorView({ state, parent: host });
      viewRef.current = view;

      return () => {
        view.destroy();
        viewRef.current = null;
      };
      // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    useEffect(() => {
      const view = viewRef.current;
      if (!view) return;
      const current = view.state.doc.toString();
      if (current !== value) {
        suppressNextChangeRef.current = true;
        try {
          view.dispatch({
            changes: { from: 0, to: current.length, insert: value },
          });
        } finally {
          suppressNextChangeRef.current = false;
        }
      }
    }, [value]);

    useEffect(() => {
      const view = viewRef.current;
      if (!view) return;
      view.dispatch({
        effects: langCompRef.current.reconfigure(getLanguageExtension(language)),
      });
    }, [language]);

    useEffect(() => {
      const view = viewRef.current;
      if (!view) return;
      if (language !== 'jsx') {
        view.dispatch(setDiagnostics(view.state, []));
        return;
      }
      const doc = view.state.doc;
      const cmDiags: Diagnostic[] = [];
      const items: JsxCompileDiagnostic[] = [...diagnostics];
      if (errorMessage && !items.some((d) => d.severity === 'error')) {
        items.unshift({ severity: 'error', message: errorMessage });
      }
      for (const item of items) {
        const loc = parseErrorLineCol(item.message);
        const lineNum = loc ? Math.max(1, Math.min(doc.lines, loc.line)) : 1;
        const lineObj = doc.line(lineNum);
        const colOffset = loc ? Math.min(Math.max(0, loc.col - 1), lineObj.length) : 0;
        const from = lineObj.from + colOffset;
        const to = Math.min(lineObj.to, Math.max(from + 1, lineObj.to));
        cmDiags.push({
          from,
          to: Math.max(from, to),
          severity: item.severity === 'error' ? 'error' : 'warning',
          message: item.hint ? `${item.message} — ${item.hint}` : item.message,
        });
      }
      view.dispatch(setDiagnostics(view.state, cmDiags));
    }, [language, diagnostics, errorMessage, value]);

    return <div ref={hostRef} id="codeEditor" className="cm-host" aria-label="Widget code editor" />;
  },
);

CodeEditor.displayName = 'CodeEditor';
