#include <stdio.h>
#include <stdlib.h>
#include <string.h>

int n, resultado;

void imprimirLinha();
int fatorial(int n);

void imprimirLinha() {
    printf("%s\n", "----------");
}

int fatorial(int n) {
    int _ret_fatorial;
    int i, acc;
    acc = 1;
    for (i = 1; i <= n; i++) {
        acc = acc * i;
    }
    _ret_fatorial = acc;
    return _ret_fatorial;
}

int main() {
    n = 5;
    imprimirLinha();
    resultado = fatorial(n);
    printf("%d\n", resultado);
    imprimirLinha();
    return 0;
}
