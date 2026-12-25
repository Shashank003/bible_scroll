# Railway Root Directory: /backend
FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    HOST=0.0.0.0 \
    SHORTS_RATINGS_DIR=/data

WORKDIR /app
COPY server.py shorts_ratings.py start.py /app/
COPY data/ /app/data/

# The entrypoint assigns the mounted directory to nobody, then drops privileges.
CMD ["python", "start.py"]
