#!/usr/bin/env bash
# One-command execution.
#   ./run.sh          -> clean test + package, then print sample valuations (--demo)
#   ./run.sh serve    -> clean test + package, then start the REST API on :8080
set -euo pipefail
cd "$(dirname "$0")"
mvn -B -q clean package
if [ "${1:-}" = "serve" ]; then
  echo "Swagger UI: http://localhost:8080/swagger-ui/index.html"
  exec java -jar target/bond-engine.jar
else
  java -jar target/bond-engine.jar --demo
fi
