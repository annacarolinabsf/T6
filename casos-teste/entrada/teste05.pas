{ Teste 05: procedimento e função }
program SubProgramas;
var
  n, resultado: integer;

procedure imprimirLinha;
begin
  writeln('----------');
end;

function fatorial(n: integer): integer;
var
  i, acc: integer;
begin
  acc := 1;
  for i := 1 to n do
    acc := acc * i;
  fatorial := acc;
end;

begin
  n := 5;
  imprimirLinha;
  resultado := fatorial(n);
  writeln(resultado);
  imprimirLinha;
end.
