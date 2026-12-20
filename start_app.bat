@echo off
title RupeeLens AI - Indian Currency Detection
cd /d "%~dp0"
set YOLO_CONFIG_DIR=%CD%\.ultralytics
echo Starting RupeeLens AI server at http://127.0.0.1:5000 ...
start "" http://127.0.0.1:5000
python app.py
pause
