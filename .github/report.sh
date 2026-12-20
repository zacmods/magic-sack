#!/bin/bash
# Puts the useful lines of a log on the run's summary page, so nobody has to dig through it.
log="$1"
[ -f "$log" ] || { echo "::error::$log was never written"; exit 0; }
text=$(grep -nE 'error:|ERROR|FATAL|Exception|Caused by|What went wrong|Could not|SMOKE-TEST|symbol:|location:|Failed' -A2 "$log" | grep -vE '^--$' | cut -c1-260 | head -110)
[ -n "$text" ] || text=$(tail -40 "$log" | cut -c1-260)
text="${text//'%'/%25}"; text="${text//$'\r'/}"; text="${text//$'\n'/%0A}"
echo "::error title=$log::$text"
tail=$(tail -25 "$log" | cut -c1-260)
tail="${tail//'%'/%25}"; tail="${tail//$'\r'/}"; tail="${tail//$'\n'/%0A}"
echo "::error title=End of $log::$tail"
