#!/bin/sh
set -eu
npm --prefix frontend ci --include=dev --no-audit --no-fund
npm --prefix frontend test
npm --prefix frontend run build
test -s frontend/dist/index.html
mvn -B -ntp clean package
test -s target/gh-quote.jar
jar tf target/gh-quote.jar | grep -qx 'BOOT-INF/classes/static/index.html'
