# Reads a server's log with Kubernetes' timestamps and prints how long Paper and each plugin took to start, as
# server, build, start, seconds and name. The time from one step's line to the next step's counts for the first, so work a
# plugin does on another thread, or before its first line, counts for whatever runs meanwhile.
function step(name) {
  if (current != "") spent[current] += now - since
  current = name
  since = now
}

{
  split(substr($1, 12), clock, ":")
  now = clock[1] * 3600 + clock[2] * 60 + clock[3]
  if (NR == 1) { began = now; start = substr($1, 1, 19) }
  if (now < began) now += 86400
}
NR == 1 { step("server files") }
/^[^ ]+ Starting .* on build / { build = $6 }
/^[^ ]+ (Downloading mojang|Applying patches)/ { step("Paper: download and patch") }
/^[^ ]+ Starting org.bukkit/ { step("Paper") }
/ Initializing plugins\.\.\./ && !/voicechat/ { step("plugin libraries") }
/ Initialized [0-9]+ plugins/ { step("Paper") }
match($0, /(Loading server plugin|Enabling) [^ ]+ v/) {
  split(substr($0, RSTART, RLENGTH), words, " ")
  step(words[length(words) - 1])
}
/ INFO\]: Preparing level / { step("worlds") }
/ Running delayed init tasks/ { step("Paper") }
/ INFO\]: Done \(/ && !done {
  step("")
  done = 1
  for (name in spent) printf "%s\t%s\t%s\t%.1f\t%s\n", server, build, start, spent[name], name
  printf "%s\t%s\t%s\t%.1f\t%s\n", server, build, start, now - began, "total"
}
END { if (!done) print "it is still starting" > "/dev/stderr" }
