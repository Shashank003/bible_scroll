"""Private series feedback; not used for ranking, recommendations or public ratings."""
import os
from pathlib import Path
import sqlite3
from uuid import UUID
from datetime import datetime, timezone


def save_rating(body, story_ids):
    if not isinstance(body, dict):
        raise ValueError('Invalid rating')
    story_id, rating, feedback_id = body.get('storyID'), body.get('rating'), body.get('feedbackID')
    if not isinstance(story_id, str) or story_id not in story_ids:
        raise ValueError('Unknown story')
    if type(rating) is not int or not 1 <= rating <= 5:
        raise ValueError('Rating must be 1 through 5')
    if not isinstance(feedback_id, str) or str(UUID(feedback_id)) != feedback_id.lower():
        raise ValueError('Invalid feedback ID')
    directory = os.environ.get('SHORTS_RATINGS_DIR')
    if not directory and os.environ.get('APP_ENV') == 'production':
        raise OSError('Persistent ratings storage is not configured')
    path = Path(directory) if directory else Path(__file__).parent / 'runtime'
    path.mkdir(parents=True, exist_ok=True)
    with sqlite3.connect(path / 'shorts-ratings.sqlite3', timeout=10) as db:
        db.execute('''CREATE TABLE IF NOT EXISTS series_ratings (
            feedback_id TEXT PRIMARY KEY, story_id TEXT NOT NULL,
            rating INTEGER NOT NULL CHECK(rating BETWEEN 1 AND 5), updated_at TEXT NOT NULL)''')
        # A retry updates the same feedback, rather than creating duplicate rows.
        db.execute('''INSERT INTO series_ratings VALUES (?, ?, ?, ?)
            ON CONFLICT(feedback_id) DO UPDATE SET rating=excluded.rating, updated_at=excluded.updated_at
            WHERE series_ratings.story_id=excluded.story_id''',
            (feedback_id.lower(), story_id, rating, datetime.now(timezone.utc).isoformat()))
