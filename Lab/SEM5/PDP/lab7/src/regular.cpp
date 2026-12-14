#include <vector>

using namespace std;

vector<int> regularMultiply(const vector<int>& a, const vector<int>& b) {
    vector<int> result(a.size() + b.size() - 1, 0);

    for (int i = 0; i < a.size(); i++) {
        for (int j = 0; j < b.size(); j++) {
            result[i + j] += a[i] * b[j];
        }
    }

    while (!result.empty() && result.back() == 0)
        result.pop_back();
    
    return result;
}