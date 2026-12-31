# /tmp/betterstreamflix_backend.py - Complete Backend Source

from flask import Flask, request, jsonify
from flask_cors import CORS
import json

app = Flask(__name__)
CORS(app)

# Supabase configuration
SUPABASE_URL = "https://your-project.supabase.co"
SUPABASE_ANON_KEY = "your-anon-key"

# In-memory anime database
anime_db = {}

@app.route('/api/anime', methods=['GET'])
def get_anime():
    anime_list = list(anime_db.values())
    return jsonify({"status": "success", "data": anime_list, "total": len(anime_list)})

@app.route('/api/anime/<anime_id>', methods=['GET'])
def get_anime_detail(anime_id):
    if anime_id in anime_db:
        return jsonify({"status": "success", "data": anime_db[anime_id]})
    return jsonify({"status": "error", "message": "Anime not found"}), 404

@app.route('/api/streams/<anime_id>', methods=['GET'])
def get_streams(anime_id):
    if anime_id in anime_db:
        anime = anime_db[anime_id]
        return jsonify({
            "status": "success",
            "data": {
                "manifest_url": f"https://example.com/streams/{anime_id}/playlist.m3u8",
                "title": anime.get("title", "Unknown"),
                "poster": anime.get("poster", ""),
                "quality": ["720p", "1080p", "4K"]
            }
        })
    return jsonify({"status": "error", "message": "Anime not found"}), 404

@app.route('/api/auth/login', methods=['POST'])
def login():
    data = request.json
    return jsonify({"status": "success", "data": {"user": data.get("email"), "session": "mock-session-token"}})

@app.route('/api/auth/register', methods=['POST'])
def register():
    return jsonify({"status": "success", "data": {"user": request.json.get("email"), "needs_verification": True}})

if __name__ == '__main__':
    print("BetterStreamflix Backend Server Starting...")
    print("Endpoints: GET /api/anime, GET /api/streams/{id}, POST /api/auth/login")
    app.run(host='0.0.0.0', port=8080, debug=True)
