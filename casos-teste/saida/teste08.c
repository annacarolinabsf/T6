#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define TAM 5

int v[5];
int i, soma;

int main() {
    soma = 0;
    for (i = 1; i <= 5; i++) {
        v[(i) - 1] = i * 2;
        soma = soma + v[(i) - 1];
    }
    printf("%d\n", soma);
    return 0;
}
