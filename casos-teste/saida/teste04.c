#include <stdio.h>
#include <stdlib.h>
#include <string.h>

int i, fat;

int main() {
    fat = 1;
    i = 1;
    while ((i <= 5)) {
        fat = fat * i;
        i = i + 1;
    }
    printf("%d\n", fat);
    for (i = 1; i <= 3; i++) {
        printf("%d\n", i);
    }
    return 0;
}
