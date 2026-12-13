import React from 'react';
import type { CompileSummary, StageBackdrop } from '../hooks/useAlloyStudio.ts';
import { IconAlert, IconSliders } from './Icons.tsx';
import { SimulatorDrawer, type SimSnapshot, type WidgetGlobalDef } from './SimulatorDrawer.tsx';

interface PreviewStageProps {
  stageRef: React.RefObject<HTMLDivElement | null>;
  canvasRef: React.RefObject<HTMLCanvasElement | null>;
  w: number;
  h: number;
  zoom: number;
  backdrop: StageBackdrop;
  onBackdropChange: (b: StageBackdrop) => void;
  onCanvasTap: (e: React.MouseEvent<HTMLCanvasElement>) => void;
  summary: CompileSummary;
  scrollX: number;
  onWallpaperScroll: (v01: number) => void;
  simOpen: boolean;
  onToggleSim: () => void;
  globals: WidgetGlobalDef[];
  sim: SimSnapshot;
  onUpdateGlobal: (name: string, value: string) => void;
  onUpdateSim: (patch: Partial<SimSnapshot>) => void;
  onResetSim: () => void;
  onInsertGlobalSnippet: () => void;
}

const BACKDROPS: Array<{ key: StageBackdrop; label: string }> = [
  { key: 'daylight', label: 'Light backdrop' },
  { key: 'slag', label: 'Dark backdrop' },
  { key: 'photo', label: 'Wallpaper backdrop' },
];

export const PreviewStage: React.FC<PreviewStageProps> = ({
  stageRef,
  canvasRef,
  w,
  h,
  zoom,
  backdrop,
  onBackdropChange,
  onCanvasTap,
  summary,
  scrollX,
  onWallpaperScroll,
  simOpen,
  onToggleSim,
  globals,
  sim,
  onUpdateGlobal,
  onUpdateSim,
  onResetSim,
  onInsertGlobalSnippet,
}) => {
  const pageNum = Math.max(1, Math.min(summary.screens, 1 + Math.round(scrollX * Math.max(0, summary.screens - 1))));
  const canvasPxW = Math.round(w * zoom);
  const canvasPxH = Math.round(h * zoom);
  const hasAlert = Boolean(summary.jsxError || summary.warnings.length > 0);

  return (
    <section className={`preview-card bg-${backdrop}`} id="previewCard">
      <div className="stage-bar">
        <div className="backdrop-swatches" role="group" aria-label="Stage backdrop">
          {BACKDROPS.map(({ key, label }) => (
            <button
              key={key}
              type="button"
              className={`bg-dot bg-dot-${key}${backdrop === key ? ' active' : ''}`}
              title={label}
              aria-label={label}
              aria-pressed={backdrop === key}
              onClick={() => onBackdropChange(key)}
            />
          ))}
        </div>

        <button
          type="button"
          className={`stage-chip${simOpen ? ' active' : ''}`}
          onClick={onToggleSim}
          title="Customize widget settings or test phone state"
        >
          <IconSliders size={12} />
          <span>{globals.length > 0 ? 'Customize' : 'Test'}</span>
          {globals.length > 0 && <span className="sim-badge">{globals.length}</span>}
        </button>
      </div>

      <div className="preview-stage" ref={stageRef}>
        <div className="canvas-wrap" style={{ width: canvasPxW, height: canvasPxH }}>
          <canvas
            id="nativeCanvas"
            ref={canvasRef}
            onClick={onCanvasTap}
            title="Live preview — click to test taps"
          />
        </div>
      </div>

      {summary.isWallpaper && (
        <div className="wp-bar">
          <div id="wpScrollWrap" className="wp-scroll-pill">
            <span id="wpPageLbl">
              Page {pageNum}/{summary.screens}
            </span>
            <input
              id="wpScrollRange"
              type="range"
              min={0}
              max={100}
              value={Math.round(scrollX * 100)}
              onChange={(e) => onWallpaperScroll(Number(e.target.value) / 100)}
            />
          </div>
        </div>
      )}

      {hasAlert && (
        <div className={`stage-alert${summary.jsxError ? ' is-error' : ' is-warn'}`} role="status">
          <IconAlert size={13} className="stage-alert-ico" />
          <div className="stage-alert-body">
            {summary.jsxError ? (
              <span>Showing last valid preview — fix the error in Widget.tsx.</span>
            ) : (
              <span>{summary.warnings[0]}{summary.warnings.length > 1 ? ` (+${summary.warnings.length - 1} more)` : ''}</span>
            )}
          </div>
        </div>
      )}

      {simOpen && (
        <SimulatorDrawer
          globals={globals}
          sim={sim}
          onUpdateGlobal={onUpdateGlobal}
          onUpdateSim={onUpdateSim}
          onResetSim={onResetSim}
          onInsertGlobalSnippet={onInsertGlobalSnippet}
          onClose={onToggleSim}
        />
      )}
    </section>
  );
};
