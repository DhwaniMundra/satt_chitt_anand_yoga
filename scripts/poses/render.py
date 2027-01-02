"""Frames of a clip: the same camera and scale from the first frame to the last, chosen so that everything fits."""

from functools import cached_property

import numpy as np
from PIL import Image

from poses.body import Body
from poses.clip import FPS, Clip, body_at, breath_at, moments, runs
from poses.figure import CREAM, Breath, View, draw_body, draw_mat, draw_props, draw_shadow, every_ball

SIZE = 720
DETAIL = 2  # drawn this many times larger, then reduced, for smooth edges
MARGIN = 44  # pixels kept clear around the figure
MAT_MARGIN = 20
LARGEST = 560  # pixels to a metre, so that a small seated figure is not blown up beyond the others


class Renderer:
    def __init__(self, clip: Clip) -> None:
        self.clip = clip
        self.stretches = runs(clip)

    def body(self, t: float) -> Body:
        return body_at(self.clip, t, self.stretches)

    @cached_property
    def reachout(self) -> tuple:
        """The figure's extent in the camera's plane, in metres, over the whole clip."""
        right, up, _ = self.clip.camera.axes()
        low, high = np.full(2, 9.0), np.full(2, -9.0)
        for t in np.arange(0, self.clip.seconds, 0.2):
            for p, r in every_ball(self.body(float(t)), Breath(1, 1, 1)):
                at = np.array([p @ right, p @ up])
                low, high = np.minimum(low, at - r), np.maximum(high, at + r)
        spare = (MARGIN - MAT_MARGIN) / LARGEST
        for x, z in ((-1, -1), (-1, 1), (1, -1), (1, 1)):  # the mat may come closer to the edge than the figure
            corner = np.array([self.clip.mat_at[0] + x * self.clip.mat[0], 0.0, self.clip.mat_at[1] + z * self.clip.mat[1]])
            at = np.array([corner @ right, corner @ up])
            low, high = np.minimum(low, at + spare), np.maximum(high, at - spare)
        for box in self.clip.props:
            for corner in np.ndindex(2, 2, 2):
                p = np.array([(box.low, box.high)[side][axis] for axis, side in enumerate(corner)])
                at = np.array([p @ right, p @ up])
                low, high = np.minimum(low, at), np.maximum(high, at)
        return low, high

    @cached_property
    def view(self) -> View:
        low, high = self.reachout
        above, beside = self.clip.room
        low, high = low - np.array([beside, 0.0]), high + np.array([beside, above])
        scale = min(LARGEST, (SIZE - 2 * MARGIN) / max(high - low))
        centre = (low + high) / 2
        if self.clip.close:
            height, *middle = self.clip.close
            scale, centre = SIZE / height, np.array(middle)
        return View(self.clip.camera, scale * DETAIL, tuple(centre), SIZE * DETAIL)

    @cached_property
    def ground(self) -> Image.Image:
        image = Image.new("RGB", (SIZE * DETAIL, SIZE * DETAIL), CREAM)
        draw_mat(image, self.view, self.clip.mat, self.clip.mat_at)
        draw_props(image, self.view, self.clip.props)
        return image

    def still(self, body: Body, breath: Breath, t: float | None = None) -> Image.Image:
        image = self.ground.copy()
        draw_shadow(image, self.view, body, breath)
        t = moments(self.clip)["hold"] if t is None else t
        hands = {name: grip(t) if callable(grip) else grip for name, grip in self.clip.hands.items()}
        painter = draw_body(image, self.view, body, breath, self.clip.glow, hands, self.clip.lifts)
        if self.clip.marks:
            self.clip.marks(painter, body, breath, t)
        return image.reduce(DETAIL)

    def frame(self, k: int) -> Image.Image:
        t = k / FPS
        return self.still(self.body(t), breath_at(self.clip, t), t)
