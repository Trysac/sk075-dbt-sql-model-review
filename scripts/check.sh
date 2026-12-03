#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
'sbt' '--batch' 'update'
'java' 'scripts/Check.java'
