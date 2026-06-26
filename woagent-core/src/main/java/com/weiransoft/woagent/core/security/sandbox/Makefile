# Makefile for Landlock JNI library

CC=gcc
CFLAGS=-Wall -fPIC -I$(JAVA_HOME)/include -I$(JAVA_HOME)/include/darwin
LDFLAGS=-shared

TARGET=liblandlock_jni.so

SOURCES=LandlockSandbox.c

all: $(TARGET)

$(TARGET): $(SOURCES)
	$(CC) $(CFLAGS) $(LDFLAGS) -o $(TARGET) $(SOURCES)

clean:
	rm -f $(TARGET)

install:
	cp $(TARGET) /usr/lib

uninstall:
	rm -f /usr/lib/$(TARGET)
