#!/bin/bash
# init.sh — Scaffold Android Jetpack Compose kit
set -e
echo "Scaffolding android-jetpack-compose-kit..."
mkdir -p app/src/main/java/com/oakstack/composekit/ui/components/buttons
mkdir -p app/src/main/java/com/oakstack/composekit/ui/components/inputs
mkdir -p app/src/main/java/com/oakstack/composekit/ui/components/cards
mkdir -p app/src/main/java/com/oakstack/composekit/ui/components/overlays
mkdir -p app/src/main/java/com/oakstack/composekit/ui/components/charts
mkdir -p app/src/main/java/com/oakstack/composekit/ui/theme
mkdir -p app/src/main/java/com/oakstack/composekit/ui/animations
mkdir -p app/src/test/java/com/oakstack/composekit

cat > settings.gradle.kts << 'EOF'
rootProject.name = "android-jetpack-compose-kit"
include(":app")
EOF

cat > .gitignore << 'EOF'
.gradle/
build/
local.properties
*.iml
.idea/
*.apk
.env
EOF

echo "✅ android-jetpack-compose-kit scaffold complete!"
