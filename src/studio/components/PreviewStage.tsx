import React from 'react';
import type { CompileSummary } from '../hooks/useAlloyStudio.ts';

interface PreviewStageProps {
  canvasRef: React.RefObject<HTMLCanvasElement | null>;
  onCanvasTap: (e: React.MouseEvent<HTMLCanvasElement>) => void;
  summary: CompileSummary;
  noticesOpen: boolean;
  onToggleNotices: () => void;
  sizeSummaryLabel: string;
  scrollX: number;
  onWallpaperScroll: (v01: number) => void;
}

export const PreviewStage: React.FC<PreviewStageProps> = ({
  canvasRef,
  onCanvasTap,
  summary,
  noticesOpen,
  onToggleNotices,
  sizeSummaryLabel,
  scrollX,
  onWallpaperScroll,
}) => {
  const pageNum = Math.max(1, Math.min(summary.screens, 1 + Math.round(scrollX * Math.max(0, summary.screens - 1))));
  const pillClass =
    summary.tone === 'err' ? 'status-pill err' : summary.tone === 'warn' ? 'status-pill warn' : 'status-pill';

  return (
    <section className="preview-card play-on" id="previewCard">
      <div className="preview-stage">
        <canvas id="nativeCanvas" ref={canvasRef} onClick={onCanvasTap} />
      </div>

      <div className="preview-foot">
        <button
          className={pillClass}
          id="compileStatus"
          title="Show compilation details, baked elements & budget"
          onClick={onToggleNotices}
        >
          {noticesOpen ? summary.fullText : summary.shortText}
        </button>

        {summary.isWallpaper && (
          <div
            id="wpScrollWrap"
            style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 11, fontWeight: 600, color: 'var(--muted)' }}
          >
            <span id="wpPageLbl">
              Page {pageNum} / {summary.screens}
            </span>
            <input
              id="wpScrollRange"
              type="range"
              min={0}
              max={100}
              value={Math.round(scrollX * 100)}
              style={{ width: 110, accentColor: 'var(--cobalt)' }}
              onChange={(e) => onWallpaperScroll(Number(e.target.value) / 100)}
            />
          </div>
        )}

        <span className="size-pill" id="sizePill">
          {sizeSummaryLabel}
        </span>
      </div>

      {noticesOpen && (
        <div className="compile-notice-panel" id="compileWarningsPanel">
          {summary.jsxError && (
            <>
              <div className="cn-head">JSX compile error</div>
              <ul>
                <li className="cn-err">{summary.jsxError}</li>
              </ul>
            </>
          )}
          {summary.bakedElements.length > 0 && (
            <>
              <div className="cn-head">
                Baked to image ({summary.bakedElements.length} · {(summary.bakedBytes / 1024).toFixed(1)} KB of 128 KB
                target / 256 KB cap)
              </div>
              <ul>
                {summary.bakedElements.map((b, i) => (
                  <li key={i} className="cn-baked">
                    {b.el} — {b.reason} ({(b.bytes / 1024).toFixed(1)} KB)
                  </li>
                ))}
              </ul>
            </>
          )}
          {summary.warnings.length > 0 && (
            <>
              <div className="cn-head">Warnings &amp; unsupported features ({summary.warnings.length})</div>
              <ul>
                {summary.warnings.map((w, i) => (
                  <li key={i} className="cn-warn">
                    {w}
                  </li>
                ))}
              </ul>
            </>
          )}
          {!summary.jsxError && !summary.bakedElements.length && !summary.warnings.length && (
            <div>
              All markup &amp; styles compiled natively to Skia layers with zero warnings
              {summary.utilityClassCount > 0 ? ` (${summary.utilityClassCount} utility classes resolved offline)` : ''}.
            </div>
          )}
          {summary.meter && <div className="cn-meter">{summary.meter}</div>}
        </div>
      )}
    </section>
  );
};
