# FoodAssistant KUMA evaluation

This module packages FoodAssistant with the persistent JSON-lines entry point
and OpenTelemetry SDK used by the course runner. One `FoodAgent` and its
conversation history stay alive for all inputs in a Case. The official session
is anonymous, uses a Toronto search center, and has no signed-in taste profile.

## Build the evaluation JAR

Run these commands from the project root in Command Prompt:

```cmd
mvn -Dmaven.repo.local=D:\MavenRepo -f kuma-eval\pom.xml package
copy /Y kuma-eval\target\foodassistant-kuma.jar Stage3-Instruction\KUMA-Java\course-demo\my-agent.jar
```

The JAR runs with `java -jar my-agent.jar --eval-session`. The course Dockerfile
uses this copied JAR together with `requirement.md` from `course-demo`.

## Run deterministic tests

From the project root in PowerShell:

```powershell
& 'C:\Program Files\apache-maven-3.10.3\bin\mvn.cmd' '-Dmaven.repo.local=D:\MavenRepo' '-f' 'kuma-eval\pom.xml' 'test'
```

The suite has 11 tests: request-constraint extraction, restaurant filtering,
filtering integration, conversation-history facts, JSON handling, and taste
profile updates. The recorded local run completed with 11 tests, 0 failures,
0 errors, and 0 skips. These tests use local data; they do not call Google
Places, Supabase, a model provider, or hosted KUMA.

## Build the Docker image and run local preflight

After copying the JAR, open PowerShell in
`Stage3-Instruction\KUMA-Java\course-demo` and build the image:

```powershell
docker build -t java-agent-eval:course .
```

Run a local check with the real agent configuration mounted read-only. Set a
JSON array of supported inputs first:

```powershell
$env:PREFLIGHT_INPUTS = '["Find a ramen restaurant in Toronto"]'
docker run --rm -e PREFLIGHT_INPUTS --mount "type=bind,source=D:\EECS3311-Course-Project\supabase.local,target=/workspace/supabase.local,readonly" --mount "type=bind,source=$($PWD.Path)\results,target=/results" java-agent-eval:course python preflight.py
```

Do not set `PREFLIGHT_MOCK_MODEL` for FoodAssistant; the mock in
`local_model.py` is for the sample calculator. The preflight runs locally and
does not submit a hosted KUMA Case, though the configured model and Places
provider may incur their usual usage charges.

## Run one official KUMA Case

The command below generates a Case and submits its Judge evaluation. It uses
the host's KUMA key and mounts `supabase.local` read-only. Do not put keys in
the repository, Docker image, report, or evidence bundle.

```powershell
$kumaSecure = Read-Host 'KUMA API key' -AsSecureString
$env:KUMA_API_KEY = [System.Net.NetworkCredential]::new('', $kumaSecure).Password
$env:KUMA_MAX_STEPS = '3'
docker run --rm -e KUMA_API_KEY -e KUMA_MAX_STEPS --mount "type=bind,source=$($PWD.Path)\results,target=/results" --mount "type=bind,source=D:\EECS3311-Course-Project\supabase.local,target=/workspace/supabase.local,readonly" java-agent-eval:course
Remove-Item Env:KUMA_API_KEY
```

Each run produces one official Case and Judge report under `results`. The
saved Stage 3 results in the evidence bundle were produced before the Section
7 source change; the local retest was not a new hosted KUMA run.
