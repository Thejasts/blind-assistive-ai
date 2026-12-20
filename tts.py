"""Thread-safe background Text-to-Speech helper using pyttsx3."""

from __future__ import annotations

import queue
import threading
import time
from typing import Any

try:
    import pyttsx3  # type: ignore

    PYTTSX3_AVAILABLE = True
except Exception:
    pyttsx3 = None
    PYTTSX3_AVAILABLE = False


class SpeechManager:
    """Runs pyttsx3 on a dedicated daemon worker thread so Flask stays responsive."""

    def __init__(self, default_rate: int = 165) -> None:
        self._queue: queue.Queue[tuple[str, int]] = queue.Queue(maxsize=3)
        self._lock = threading.Lock()
        self._last_text = ""
        self._last_time = 0.0
        self.default_rate = default_rate
        self.available = PYTTSX3_AVAILABLE
        self.last_error: str | None = None if PYTTSX3_AVAILABLE else "pyttsx3 is not installed."
        self._started = False
        self._worker: threading.Thread | None = None

    def _ensure_worker(self) -> None:
        if self._started or not self.available:
            return
        with self._lock:
            if not self._started:
                self._worker = threading.Thread(target=self._loop, daemon=True, name="tts-worker")
                self._worker.start()
                self._started = True

    def _loop(self) -> None:
        pythoncom = None
        try:
            import pythoncom as _pythoncom  # type: ignore

            pythoncom = _pythoncom
            pythoncom.CoInitialize()
        except Exception:
            pythoncom = None

        try:
            engine = pyttsx3.init()
            engine.setProperty("rate", self.default_rate)
            # Prefer an English voice (Indian English if present)
            for voice in engine.getProperty("voices") or []:
                name_lower = (getattr(voice, "name", "") or "").lower()
                if "india" in name_lower or "ravi" in name_lower or "heera" in name_lower:
                    engine.setProperty("voice", voice.id)
                    break
        except Exception as exc:
            self.available = False
            self.last_error = f"TTS engine init failed: {exc}"
            if pythoncom is not None:
                try:
                    pythoncom.CoUninitialize()
                except Exception:
                    pass
            return

        while True:
            text, rate = self._queue.get()
            try:
                engine.setProperty("rate", rate)
                engine.say(text)
                engine.runAndWait()
                self.last_error = None
            except Exception as exc:
                self.last_error = str(exc)
            finally:
                self._queue.task_done()

    def speak(self, text: str, rate: int | None = None, cooldown_s: float = 0.0) -> dict[str, Any]:
        cleaned = (text or "").strip()
        if not cleaned:
            return {"ok": False, "queued": False, "reason": "Empty speech text."}
        if not self.available:
            return {"ok": False, "queued": False, "reason": self.last_error or "TTS unavailable."}

        now = time.monotonic()
        with self._lock:
            if (
                cooldown_s > 0
                and cleaned == self._last_text
                and (now - self._last_time) < cooldown_s
            ):
                return {"ok": True, "queued": False, "reason": "Suppressed by cooldown."}
            self._last_text = cleaned
            self._last_time = now

        self._ensure_worker()
        speech_rate = int(max(100, min(260, rate or self.default_rate)))

        # Drop stale pending speech so announcements always reflect the latest frame
        try:
            while self._queue.full():
                self._queue.get_nowait()
                self._queue.task_done()
        except queue.Empty:
            pass

        try:
            self._queue.put_nowait((cleaned, speech_rate))
            return {"ok": True, "queued": True, "text": cleaned, "rate": speech_rate}
        except queue.Full:
            return {"ok": False, "queued": False, "reason": "Speech queue busy."}

    def get_status(self) -> dict[str, Any]:
        return {
            "available": self.available,
            "engine": "pyttsx3",
            "default_rate": self.default_rate,
            "last_error": self.last_error,
        }
