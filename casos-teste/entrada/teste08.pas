{ Teste 08: constantes e array }
program ArrayTest;
const
  TAM = 5;
var
  v: array[1..5] of integer;
  i, soma: integer;
begin
  soma := 0;
  for i := 1 to 5 do
  begin
    v[i] := i * 2;
    soma := soma + v[i];
  end;
  writeln(soma);
end.
