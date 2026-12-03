class Gramatica:
    def __init__(self):
        self.reguli = []

    def citeste_din_fisier(self, nume_fisier):
        with open(nume_fisier, "r") as fisier:
            for linie in fisier:
                linie = linie.strip()

                if not linie:
                    continue

                stanga, dreapta = linie.split("->")

                stanga = stanga.strip()
                dreapta = dreapta.strip()

                if len(stanga) != 1:
                    raise ValueError("Left only 1")

                self.reguli.append((stanga, dreapta))

    def reguli_recursive(self):
        recursive = []

        for stanga, dreapta in self.reguli:
            if stanga in dreapta:
                recursive.append((stanga, dreapta))

        return recursive

    def afiseaza_reguli_recursive(self):
        recursive = self.reguli_recursive()

        if not recursive:
            print("None")
            return

        for stanga, dreapta in recursive:
            print(f"{stanga} -> {dreapta}")


if __name__ == "__main__":
    gramatica = Gramatica()
    gramatica.citeste_din_fisier("gramatica.txt")
    gramatica.afiseaza_reguli_recursive()
