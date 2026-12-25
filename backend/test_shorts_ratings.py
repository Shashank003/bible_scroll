import os
from pathlib import Path
import sqlite3
import tempfile
import unittest
from unittest.mock import patch
from uuid import uuid4
from shorts_ratings import save_rating


class SeriesRatingsTests(unittest.TestCase):
    def test_persistence_and_idempotent_retry(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ, {'SHORTS_RATINGS_DIR': directory}):
            feedback = {'storyID': 'adam-and-eve', 'feedbackID': str(uuid4()), 'rating': 4}
            save_rating(feedback, {'adam-and-eve'})
            save_rating(feedback, {'adam-and-eve'})
            feedback['rating'] = 5
            save_rating(feedback, {'adam-and-eve'})
            with sqlite3.connect(Path(directory) / 'shorts-ratings.sqlite3') as db:
                self.assertEqual(db.execute('SELECT story_id, rating FROM series_ratings').fetchall(), [('adam-and-eve', 5)])

    def test_invalid_values_do_not_create_database(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ, {'SHORTS_RATINGS_DIR': directory}):
            for rating in [0, 6, True, 2.5, '5', None]:
                with self.assertRaises(ValueError):
                    save_rating({'storyID': 'adam-and-eve', 'feedbackID': str(uuid4()), 'rating': rating}, {'adam-and-eve'})
            with self.assertRaises(ValueError):
                save_rating({'storyID': 'unknown', 'feedbackID': str(uuid4()), 'rating': 5}, {'adam-and-eve'})
            with self.assertRaises(ValueError):
                save_rating({'storyID': 'adam-and-eve', 'feedbackID': 'invalid', 'rating': 5}, {'adam-and-eve'})
            self.assertFalse(list(Path(directory).iterdir()))

    def test_production_requires_configured_storage(self):
        with patch.dict(os.environ, {'APP_ENV': 'production', 'SHORTS_RATINGS_DIR': ''}):
            with self.assertRaises(OSError):
                save_rating({'storyID': 'adam-and-eve', 'feedbackID': str(uuid4()), 'rating': 5}, {'adam-and-eve'})

if __name__ == '__main__':
    unittest.main()
