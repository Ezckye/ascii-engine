@echo off
rem Compile the engine and package it as a library JAR. Needs JDK 17+.
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
if not exist dist mkdir dist
dir /s /b src\main\java\*.java > out\sources.txt
javac --release 17 -d out @out\sources.txt || exit /b 1
del out\sources.txt
jar --create --file dist\ascii-engine.jar -C out . || exit /b 1
echo built dist\ascii-engine.jar
