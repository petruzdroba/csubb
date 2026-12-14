#pragma once

#include <vector>

std::vector<int> regularMultiply(
    const std::vector<int>& a,
    const std::vector<int>& b
);

std::vector<int> karatsubaMultiply(
    const std::vector<int>& a,
    const std::vector<int>& b
);

std::vector<int> regularMPIMultiply(
    const std::vector<int>& a,
    const std::vector<int>& b
);

std::vector<int> karatsubaMPIMultiply(
    const std::vector<int>& a,
    const std::vector<int>& b
);