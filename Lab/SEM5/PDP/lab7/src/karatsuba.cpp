#include <vector>
#include <algorithm>

#include "algorithms.hpp"
#define THRESHOLD 32

using namespace std;

void trim(vector<int>& a) {
    while (!a.empty() && a.back() == 0) {
        a.pop_back();
    }
}

vector<int> add(const vector<int>& a, const vector<int>& b) {
    vector<int> result(max(a.size(), b.size()), 0);

    for (int i = 0; i < a.size(); i++)
        result[i] += a[i];

    for (int i = 0; i < b.size(); i++)
        result[i] += b[i];

    trim(result);
    return result;
}

vector<int> subtract(const vector<int>& a, const vector<int>& b) {
    vector<int> result(max(a.size(), b.size()), 0);

    for (int i = 0; i < a.size(); i++)
        result[i] += a[i];

    for (int i = 0; i < b.size(); i++)
        result[i] -= b[i];

    trim(result);
    return result;
}

void addTo(vector<int>& result, const vector<int>& value, int offset) {
    for (int i = 0; i < value.size(); i++)
        result[i + offset] += value[i];
}

vector<int> karatsubaMultiply(const vector<int>& a, const vector<int>& b) {
    if (a.empty() || b.empty())
        return {};

    if (min(a.size(), b.size()) <= THRESHOLD) {
        return regularMultiply(a, b);
    }

    int half = max(a.size(), b.size()) / 2;

    vector<int> a0(a.begin(), a.begin() + min((int)a.size(), half));
    vector<int> a1(a.begin() + min((int)a.size(), half), a.end());

    vector<int> b0(b.begin(), b.begin() + min((int)b.size(), half));
    vector<int> b1(b.begin() + min((int)b.size(), half), b.end());

    vector<int> z0 = karatsubaMultiply(a0, b0);
    vector<int> z2 = karatsubaMultiply(a1, b1);

    vector<int> z1 = karatsubaMultiply(add(a0, a1), add(b0, b1));

    z1 = subtract(subtract(z1, z0), z2);

    vector<int> result(a.size() + b.size() - 1, 0);

    addTo(result, z0, 0);
    addTo(result, z1, half);
    addTo(result, z2, 2 * half);

    trim(result);
    return result;
}