#!/bin/bash

set -e

cd "$(dirname "$0")"
exec ./gradlew :concurrentutil:generateConcurrentMaps
