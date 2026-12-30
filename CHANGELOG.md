# Changelog

## 5.0
- Masking tape layer: draw translucent tape over answers, tap tape to reveal/hide (state saved with the page; export shows tape as tape)
- Hold-to-shape: draw a line/circle/rectangle with the pen and hold still ~0.5s to snap it clean (Settings toggle; handwriting does not snap)
- Scratch erase: rapidly scribble back and forth over a stroke with the pen to erase it, undoable (Settings toggle; strict anti-misjudge: pen only, >=3 reversals, small area, high speed)
- Compression only for Notion sync: normal export is never compressed (full vector ink, full photo quality). Notion sync generates the full-quality PDF first and only compresses the whole file into 4.5-4.9MB if it exceeds the 5MB free limit - no splitting, no stroke thinning (pressure peaks kept, velocity thinning off, radius compensated; rendered ink width verified within ~2%)

## 4.9
- Notion uploads over the free-plan 5MB limit are no longer split: the whole notebook PDF is compressed under the limit as ONE file. Vector stroke simplification + background downscale first (ink stays sharp), raster dpi ladder only if still over; old split parts on the row are replaced

## 4.8
- Notion uploads over the free-plan 5MB limit are handled automatically: the PDF is split into parts at full vector quality (no compression, no blur); only a single page that alone exceeds the limit is raster-compressed at high dpi

## 4.7
- Search inside notes: per-page keywords (editor menu) + typed text auto-indexed; home search jumps to the matching page. Handwriting itself is not OCR-recognised (no offline model fits this app) — keywords are the bridge
- More paper: small grid, manuscript, day planner, checklist, two columns; custom paper templates and line colours
- Page-level Notion re-sync: sync just the current page, replacing only that page PDF on the row
- Interface languages: Traditional Chinese (Hong Kong / Taiwan), Simplified Chinese, English (main interface; some deep dialogs remain Cantonese)

## 4.6
- Crisp ink: vector rendering at device resolution (no blurry upscale when zoomed); vector logo/icons; higher-resolution exam import

## 4.5
- Each notebook page remembers zoom and position; reopening returns to the same view

## 4.4
- Eraser: optional "return to pen after erasing" (Settings, on by default)

## 4.3
- Fix version display/update loop (read real installed version)
- Verify downloaded update APK before installing

## 4.2
- Pen width in mm now matches actual stroke width; finer sizes down to 0.20 mm

## 4.1
- Stronger pressure response; pen pressure test in Settings

## 4.0
- ANR fixes: all IO/rendering moved off the main thread; main-thread timing log

## 3.9
- Multi-select: cancel button, auto-exit at zero selected

## 3.8
- Zoom preserved across Settings; Saber-like pen sizes; dark home previews; fix strokes vanishing while zooming

## 3.7
- Paper lines fixed to page while zooming; A4-ratio home thumbnails; original logo restored

## 3.6
- Pinch zoom anchored to finger midpoint; highlighter round start cap; A4 default page; stroke shape tuning

## 3.5
- Notion API 2025-09-03 (multiple data sources); per-pen width/colour; dark palette and paper boundary

## 3.4
- Fix Notion database discovery

## 3.3
- Downloaded update file auto-deleted after updating

## 3.2
- Saber-style interface throughout

## 3.1
- Built-in update source

## 3.0
- Saber-style toolbar; text tool

## 2.9
- Pen feel, no shrink on lift, pen outside paper pans, redrawn icons

## 2.8
- Notion direct sync, multi-select upload, subject tags

## 2.6
- Open PDF/images with YogaNotes; faster dense thumbnails

## 2.5
- Department review fixes: save ordering, import safety, performance

## 2.4
- Smart dark mode for exam PDFs; backup/restore

## 2.3
- perfect-freehand-style stroke outlines

## 2.2
- Dense-page performance, nine paper templates, power-saving mode

## 2.1
- Folders, lasso, shapes, insert image

## 2.0
- Material redesign

## 1.1
- PDF/PNG import, update checker

## 1.0
- First release: notebooks, pressure pen, highlighter, eraser, export
