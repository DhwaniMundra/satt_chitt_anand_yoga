"""Every clip by its key in content/curriculum.json; <key>__<sequence> is a version for one sequence only."""

from poses import breathing, gentle, lying, seated, standing

CLIPS = {clip.key: clip for group in (standing, seated, lying, breathing, gentle) for clip in group.CLIPS}
