// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

#pragma once

#include <cmath>
#include <SkCanvas.h>
#include <SkDrawable.h>
#include <SkMatrix.h>
#include <SkPicture.h>
#include <SkPictureRecorder.h>
#include "Paragraph.h"

/**
 * Keeps text steady while its layer moves or scales.
 *
 * Below 18 device pixels Skia draws glyphs from bitmaps: it rounds every baseline to a whole pixel and
 * renders new bitmaps for every scale. Text that moves slowly then jumps by up to half a pixel, and a page
 * that zooms re-renders all of its glyphs on every frame. High density phones never get there.
 *
 * The matrix is only known when the recorded layer is played back, so the choice is made in onDraw:
 *  - at rest: unchanged, crisp bitmaps;
 *  - moving by a fraction of a pixel: bitmaps placed at the exact position;
 *  - scaling on the GPU: distance field glyphs, which are slightly softer but reused for every scale.
 */
class MochiMovingText : public SkDrawable {
public:
    static void Draw(skia::textlayout::Paragraph* paragraph, SkCanvas* canvas, float x, float y) {
        SkPictureRecorder recorder;
        paragraph->paint(recorder.beginRecording(kEverywhere), x, y);
        sk_sp<SkDrawable> text(new MochiMovingText(recorder.finishRecordingAsPicture()));
        canvas->drawDrawable(text.get());
    }

protected:
    SkRect onGetBounds() override { return kEverywhere; }

    size_t onApproximateBytesUsed() override { return sizeof(*this) + picture->approximateBytesUsed(); }

    sk_sp<SkPicture> onMakePictureSnapshot() override { return picture; }

    void onDraw(SkCanvas* canvas) override {
        const SkMatrix matrix = canvas->getLocalToDeviceAs3x3();
        if (matrix.isScaleTranslate()) {
            const bool scaled = !near(matrix.getScaleX(), 1.0f, 0.001f) || !near(matrix.getScaleY(), 1.0f, 0.001f);
            if (scaled && canvas->recordingContext()) {
                // Skia uses distance fields at any size under perspective. This much of it moves nothing.
                SkMatrix perspective;
                perspective.setPerspY(1e-12f);
                canvas->concat(perspective);
            } else if (scaled || !near(matrix.getTranslateY(), std::round(matrix.getTranslateY()), 0.01f)) {
                // Baselines are only rounded when the text is exactly axis aligned. Skia rounds the tilt to
                // 1/1024, so it has to exceed half of that. It adds 0.15 px over a 300 px line.
                canvas->concat(SkMatrix::Skew(0.0f, 1.0f / 2000.0f));
            }
        }
        picture->playback(canvas);
    }

private:
    explicit MochiMovingText(sk_sp<SkPicture> picture) : picture(std::move(picture)) {}

    static bool near(float a, float b, float tolerance) { return std::fabs(a - b) < tolerance; }

    static constexpr SkRect kEverywhere{-1e6f, -1e6f, 1e6f, 1e6f};

    sk_sp<SkPicture> picture;
};
