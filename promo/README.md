# Tamam intro video (it was called Daily Dua before)
Vertical 1080x1920, 30 fps, 69.7 s. Voice: ElevenLabs "Brian - Calm Friendly Narrator" (`Hi3DUV8jHzbYsJRTGATD`), eleven_v4. Sound effects only, no music.
1. `dua-film.yml` captures every screen on black and on white (`FilmShots.kt`); subtract the two to cut the screens out.
2. `Film.kt` draws each frame over the app's own moving backgrounds (`Backdrops.kt`). `f()` maps voice time to film time; keep it the same as `off()` in `mix.py`.
3. `r.sh stills 1,2.5` for review pictures, `r.sh video START END out.mp4` for a part; join the parts, then add `mix.wav`.
