#!/bin/sh
# Launch CampusAtlas. Enter your Oracle credentials in the application's
# login dialog when it opens.

if which gradle >/dev/null 2>&1; then
	exec gradle run
else
	exec ./gradlew run
fi
