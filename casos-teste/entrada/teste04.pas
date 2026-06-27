{ Teste 04: laço while e for }
program Lacos;
var
  i, fat: integer;
begin
  fat := 1;
  i := 1;
  while i <= 5 do
  begin
    fat := fat * i;
    i := i + 1;
  end;
  writeln(fat);

  for i := 1 to 3 do
    writeln(i);
end.
