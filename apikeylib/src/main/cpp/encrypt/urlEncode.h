#ifndef APIKEYNATIVELIB_URLENCODE_H
#define APIKEYNATIVELIB_URLENCODE_H

#include <string>

inline bool IsUnreservedChar(unsigned char ch) {
    return (ch >= 'A' && ch <= 'Z') ||
           (ch >= 'a' && ch <= 'z') ||
           (ch >= '0' && ch <= '9') ||
           ch == '-' || ch == '_' || ch == '.' || ch == '~';
}

inline unsigned char ToHex(unsigned char x) {
    return static_cast<unsigned char>(x > 9 ? x + 55 : x + 48);
}

inline unsigned char FromHex(unsigned char x) {
    if (x >= 'A' && x <= 'Z') return static_cast<unsigned char>(x - 'A' + 10);
    if (x >= 'a' && x <= 'z') return static_cast<unsigned char>(x - 'a' + 10);
    if (x >= '0' && x <= '9') return static_cast<unsigned char>(x - '0');
    return 0;
}

inline std::string UrlEncode(const std::string &str) {
    std::string result;
    result.reserve(str.size());
    for (unsigned char ch : str) {
        if (IsUnreservedChar(ch)) {
            result.push_back(static_cast<char>(ch));
        } else if (ch == ' ') {
            result.push_back('+');
        } else {
            result.push_back('%');
            result.push_back(static_cast<char>(ToHex(ch >> 4)));
            result.push_back(static_cast<char>(ToHex(ch & 0x0F)));
        }
    }
    return result;
}

inline std::string UrlDecode(const std::string &str) {
    std::string result;
    result.reserve(str.size());
    const size_t length = str.length();
    for (size_t i = 0; i < length; ++i) {
        if (str[i] == '+') {
            result.push_back(' ');
        } else if (str[i] == '%' && i + 2 < length) {
            unsigned char high = FromHex(static_cast<unsigned char>(str[++i]));
            unsigned char low = FromHex(static_cast<unsigned char>(str[++i]));
            result.push_back(static_cast<char>((high << 4) | low));
        } else {
            result.push_back(str[i]);
        }
    }
    return result;
}

#endif // APIKEYNATIVELIB_URLENCODE_H
