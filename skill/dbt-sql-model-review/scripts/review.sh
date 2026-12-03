#!/bin/sh
# Lite offline review of a dbt project: rules SK075-R01, SK075-R04, SK075-R07.
# usage: review.sh DIR   (DIR contains models/)
# Prints file:line: RULE message. Exit 0 no findings, 1 findings, 2 usage error.
if [ "$#" -ne 1 ] || [ ! -d "$1/models" ]; then
  echo "usage: review.sh DIR (DIR must contain models/)" >&2
  exit 2
fi
dir=$1
here=$(dirname "$0")
nl='
'
files=$(find "$dir/models" -type f \( -name '*.sql' -o -name '*.yml' -o -name '*.yaml' \) | sort)
if [ -z "$files" ]; then
  exit 0
fi
IFS=$nl
set -f
awk -f "$here/review.awk" $files
