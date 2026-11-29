#!/usr/bin/env bash
# Compila e executa TODOS os testes de src/test/java (classes *Test), com asserções habilitadas (-ea).
set -euo pipefail
cd "$(dirname "$0")"
./build.sh
# O java do Windows (chamado pelo Git Bash, MSYS ou Cygwin) separa o classpath com ';'.
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) SEP=';' ;;
  *) SEP=':' ;;
esac
LIBS=$(ls libs/*.jar | tr '\n' "$SEP")
CLASSES=$(cd src/test/java && find . -name '*Test.java' | sed 's|^\./||; s|\.java$||; s|/|.|g' | tr '\n' ' ')
java -ea -Dfile.encoding=UTF-8 -cp "out/main${SEP}out/test${SEP}$LIBS" org.junit.runner.JUnitCore $CLASSES
