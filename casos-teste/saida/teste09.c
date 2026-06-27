#include <stdio.h>
#include <stdlib.h>
#include <string.h>

double x;
char nome[256];
char c;

int main() {
    scanf("%s", nome);
    scanf("%lf", &x);
    scanf("%c", &c);
    printf("%s\n", nome);
    printf("%lf\n", x);
    printf("%c\n", c);
    return 0;
}
