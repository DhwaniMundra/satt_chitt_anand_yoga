"""Every clip by its key in content/curriculum.json."""

from poses import breathing, lying, seated, standing

CLIPS = {clip.key: clip for group in (standing, seated, lying, breathing) for clip in group.CLIPS}
