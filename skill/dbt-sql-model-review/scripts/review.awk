# Lite dbt review: SK075-R01 (no tests), SK075-R04 (SELECT * outside staging), SK075-R07 (no description).
# Heuristic and line based. Inert text checks only; nothing is executed.
function say(file, line, rule, msg) {
  print file ":" line ": " rule " " msg
  found = 1
}
FNR == 1 { inmodels = 0; cur = "" }
FILENAME ~ /\.ya?ml$/ {
  text = $0
  sub(/[ \t]+#.*$/, "", text)
  sub(/[ \t\r]+$/, "", text)
  if (text ~ /^[ \t]*$/) next
  pad = text
  sub(/[^ ].*$/, "", pad)
  width = length(pad)
  body = text
  sub(/^ +/, "", body)
  if (width == 0 && body !~ /^- /) { inmodels = (body ~ /^models:/); cur = ""; next }
  if (!inmodels) next
  if (body ~ /^- name:/) {
    value = body
    sub(/^- name:[ ]*/, "", value)
    gsub(/["']/, "", value)
    if (cur == "" || width <= curwidth) {
      cur = value; curwidth = width; colwidth = -1
      listed[cur] = 1; ymlfile[cur] = FILENAME; ymlline[cur] = FNR
    } else {
      colwidth = width
    }
    next
  }
  if (cur == "") next
  if (body ~ /^description:/) {
    value = body
    sub(/^description:[ ]*/, "", value)
    if (value != "" && value != "\"\"" && value != "''" && !(colwidth >= 0 && width > colwidth)) hasdesc[cur] = 1
    next
  }
  if (body ~ /^columns:/) { colwidth = -1; next }
  if (body ~ /^(data_)?tests:/) hastests[cur] = 1
  next
}
FILENAME ~ /\.sql$/ {
  if (FNR == 1) {
    count += 1
    sqlfile[count] = FILENAME
    name = FILENAME
    sub(/^.*\//, "", name)
    sub(/\.sql$/, "", name)
    sqlname[count] = name
    staging = (FILENAME ~ /\/staging\//)
  }
  code = tolower($0)
  sub(/--.*$/, "", code)
  if (!staging && code ~ /select[ \t]+(distinct[ \t]+)?([a-z_][a-z0-9_]*\.)?\*/) say(FILENAME, FNR, "SK075-R04", "SELECT * in a non-staging model")
}
END {
  for (i = 1; i <= count; i++) {
    name = sqlname[i]
    if (!(name in hastests)) say(sqlfile[i], 1, "SK075-R01", "model " name " has no test in schema.yml")
    if (!(name in listed)) say(sqlfile[i], 1, "SK075-R07", "model " name " has no description")
    else if (!(name in hasdesc)) say(ymlfile[name], ymlline[name], "SK075-R07", "model " name " has no description")
  }
  exit (found ? 1 : 0)
}
