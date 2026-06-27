#include <stdio.h>
#include <stdlib.h>
#include <string.h>

int x;

int main() {
    x = 5;
    if ((x > 3)) {
        printf("%s\n", "maior");
    } else {
        printf("%s\n", "menor ou igual");
    }
    return 0;
}
