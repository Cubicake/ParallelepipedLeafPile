#!/bin/bash

set -e

cd templates

rm -f *.class

javac --release 21 GenerateSources.java Preprocessor.java

java GenerateSources . ..
