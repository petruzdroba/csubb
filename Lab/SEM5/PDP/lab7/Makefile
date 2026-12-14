CXX = mpicxx
CXXFLAGS = -std=c++17 -O2 

TARGET = polynomial-mpi.exe

SOURCES = \
	src/main.cpp \
	src/regular.cpp \
	src/karatsuba.cpp \
	src/regular_mpi.cpp \
	src/karatsuba_mpi.cpp

all:
	$(CXX) $(CXXFLAGS) $(SOURCES) -o $(TARGET)

clean:
	rm -f $(TARGET)

.PHONY: all clean