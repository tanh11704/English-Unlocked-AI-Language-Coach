"""Print vectors to stdout. Requires the unmodified fsrs 5.1.3 wheel on PYTHONPATH."""
import hashlib
import json
from datetime import datetime, timedelta, timezone
from pathlib import Path
from unittest.mock import patch

import fsrs
from fsrs import Card, Rating, Scheduler

SHA256 = "242616570261d79318b3a9af22de93e97806b9813cc7194c2a0d844959d36726"
wheel = Path(fsrs.__file__).parents[1]
if hashlib.sha256(wheel.read_bytes()).hexdigest() != SHA256:
    raise ValueError("Expected the original PyPI wheel for fsrs==5.1.3")

DAY = 86400
START = datetime(2026, 1, 1, tzinfo=timezone.utc)
# Each pair is (seconds since previous review, rating). 1..4 = Again..Easy.
SCENARIOS = {
    "learn": [(0, 1), (60, 2), (330, 3), (600, 3), (3 * DAY, 3)],
    "hard": [(0, 2), (330, 2), (330, 4), (18 * DAY, 2)],
    "repeat": [(0, 3), (600, 2), (600, 1), (60, 4), (3600, 3)],
    "lapse": [(0, 4), (30 * DAY, 1), (600, 1), (600, 2), (600, 3), (DAY, 4)],
    "late": [(0, 4), (180 * DAY, 3), (365 * DAY, 1), (600, 4)],
    "long": [(0, 4)] + [(365 * DAY, 4)] * 7,
}


def sequence(name, steps, retention):
    scheduler = Scheduler(desired_retention=retention)
    now = START
    card = Card(card_id=1, due=now)
    reviews = []
    for i, (elapsed, rating) in enumerate(steps):
        now += timedelta(seconds=elapsed)
        retrievability = card.get_retrievability(now)
        draw = (0.125, 0.5, 0.875)[i % 3]
        with patch("fsrs.fsrs.random", return_value=draw):
            card, _ = scheduler.review_card(card, Rating(rating), now)
        reviews.append(dict(
            elapsedSeconds=elapsed, rating=rating, draw=draw,
            state=card.state.name.upper(), step=card.step,
            difficulty=card.difficulty, stability=card.stability,
            retrievability=retrievability, due=int(card.due.timestamp()),
        ))
    return dict(name=name, retention=retention, reviews=reviews)


print(json.dumps(dict(
    reference="py-fsrs 5.1.3", sha256=SHA256, start=int(START.timestamp()),
    cases=[sequence(name, steps, r) for r in (0.90, 0.80, 0.97)
           for name, steps in SCENARIOS.items()],
), indent=2, allow_nan=False))
