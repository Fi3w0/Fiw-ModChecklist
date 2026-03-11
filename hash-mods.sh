#!/bin/bash
# Usage: ./hash-mods.sh /path/to/mods/folder
# Prints the SHA-256 hash of every JAR in the given folder, formatted for whitelist.json

MODS_DIR="${1:-.}"

if [ ! -d "$MODS_DIR" ]; then
    echo "Usage: $0 /path/to/mods/folder"
    exit 1
fi

echo "SHA-256 hashes for mods in: $MODS_DIR"
echo "---------------------------------------"
for jar in "$MODS_DIR"/*.jar; do
    name=$(basename "$jar" .jar)
    hash=$(sha256sum "$jar" | awk '{print $1}')
    echo "  { \"id\": \"$name\", \"sha256\": \"$hash\" },"
done
