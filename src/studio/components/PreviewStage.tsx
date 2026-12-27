import React from 'react';
import type { CompileSummary, StageBackdrop } from '../hooks/useAlloyStudio.ts';
import { cssUrl } from '../look.ts';
import { IconAlert, IconSliders } from './Icons.tsx';
import { SimulatorDrawer, type SimSnapshot, type WidgetApiDef, type WidgetGlobalDef } from './SimulatorDrawer.tsx';

interface PreviewStageProps {
  stageRef: React.RefObject<HTMLDivElement | null>;
  canvasRef: React.RefObject<HTMLCanvasElement | null>;
  w: number;
  h: number;
  zoom: number;
  backdrop: StageBackdrop;
  /** The look's wallpaper, shown behind the widget on the wallpaper backdrop. */
  wallpaper?: string;
  onBackdropChange: (b: StageBackdrop) => void;
  onCanvasTap: (e: React.MouseEvent<HTMLCanvasElement>) => void;
  summary: CompileSummary;
  scrollX: number;
  onWallpaperScroll: (v01: number) => void;
  simOpen: boolean;
  onToggleSim: () => void;
  globals: WidgetGlobalDef[];
  apis: WidgetApiDef[];
  sim: SimSnapshot;
  onUpdateGlobal: (name: string, value: string) => void;
  onFetchApi: (apiId: string) => Promise<boolean>;
  onSetApiHeader: (apiId: string, key: string, value: string) => void;
  onInsertSnippet: (code: string, targetTab?: 'jsx' | 'css') => void;
  onOpenAddApi: () => void;
  onUpdateSim: (patch: Partial<SimSnapshot>) => void;
  onResetSim: () => void;
  onFireEvent?: (name: string, payload?: string) => void;
  onClearSceneVars?: () => void;
  onInsertGlobalSnippet: () => void;
}

const BACKDROPS: Array<{ key: StageBackdrop; label: string }> = [
  { key: 'daylight', label: 'Light backdrop' },
  { key: 'slag', label: 'Dark backdrop' },
  { key: 'photo', label: 'The look’s wallpaper' },
];

export const PreviewStage: React.FC<PreviewStageProps> = ({
  stageRef,
  canvasRef,
  w,
  h,
  zoom,
  backdrop,
  wallpaper,
  onBackdropChange,
  onCanvasTap,
  summary,
  scrollX,
  onWallpaperScroll,
  simOpen,
  onToggleSim,
  globals,
  apis,
  sim,
  onUpdateGlobal,
  onFetchApi,
  onSetApiHeader,
  onInsertSnippet,
  onOpenAddApi,
  onUpdateSim,
  onResetSim,
  onFireEvent,
  onClearSceneVars,
  onInsertGlobalSnippet,
}) => {
  const pageNum = Math.max(1, Math.min(summary.screens, 1 + Math.round(scrollX * Math.max(0, summary.screens - 1))));
  const canvasPxW = Math.round(w * zoom);
  const canvasPxH = Math.round(h * zoom);
  const hasAlert = Boolean(summary.jsxError || summary.warnings.length > 0);
  const chipLabel = globals.length > 0 ? 'Customize' : apis.length > 0 ? 'APIs' : 'Test';
  const chipBadge = globals.length > 0 ? globals.length : apis.length > 0 ? apis.length : 0;

  return (
    <section
      className={`preview-card bg-${backdrop}`}
      id="previewCard"
      style={backdrop === 'photo' && wallpaper ? { background: `center / cover ${cssUrl(wallpaper)}` } : undefined}
    >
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
          title="Customize widget settings, test APIs, or simulate phone state"
        >
          <IconSliders size={12} />
          <span>{chipLabel}</span>
          {chipBadge > 0 && <span className="sim-badge">{chipBadge}</span>}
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
          apis={apis}
          sim={sim}
          onUpdateGlobal={onUpdateGlobal}
          onFetchApi={onFetchApi}
          onSetApiHeader={onSetApiHeader}
          onInsertSnippet={onInsertSnippet}
          onOpenAddApi={onOpenAddApi}
          onUpdateSim={onUpdateSim}
          onResetSim={onResetSim}
          onFireEvent={onFireEvent}
          onClearSceneVars={onClearSceneVars}
          onInsertGlobalSnippet={onInsertGlobalSnippet}
          onClose={onToggleSim}
        />
      )}
    </section>
  );
};
