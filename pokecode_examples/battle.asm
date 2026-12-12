# battle.asm - Pikachu vs Charmander battle simulator  (Pokecode)
#
# Two Pokemon take turns attacking. Pikachu always attacks first each round.
# A Pokemon faints when its HP reaches 0 or below. The program prints the
# HP of the defender after every attack, then the winner, then the number
# of rounds the battle lasted.
#
# INPUT (4 whole numbers, one per line):
#   1. Pikachu's HP        2. Pikachu's attack damage
#   3. Charmander's HP     4. Charmander's attack damage
#
# EXAMPLE: inputs 35, 12, 39, 10  ->  27 25 15 15 3 5 -9, then
#          PIKACHU WINS, then 4   (one value per line)
#
# Registers (Party):
#   $t0 Pikachu HP      $t1 Pikachu damage
#   $t2 Charmander HP   $t3 Charmander damage
#   $t4 round counter   $t5 scratch (letters to print)
listen $t0                  # Pikachu HP
listen $t1                  # Pikachu damage
listen $t2                  # Charmander HP
listen $t3                  # Charmander damage
catch $t4, 0                # rounds = 0

round:
levelup $t4, 1              # rounds = rounds + 1

# --- Pikachu attacks Charmander ---
hurt $t2, $t2, $t1          # Charmander HP = Charmander HP - Pikachu damage
shout $t2                   # print Charmander's remaining HP
weak $t2, pikachu_wins      # HP below 0  -> Charmander fainted
faint $t2, pikachu_wins     # HP exactly 0 -> Charmander fainted

# --- Charmander attacks Pikachu ---
hurt $t0, $t0, $t3          # Pikachu HP = Pikachu HP - Charmander damage
shout $t0                   # print Pikachu's remaining HP
weak $t0, charmander_wins   # HP below 0  -> Pikachu fainted
faint $t0, charmander_wins  # HP exactly 0 -> Pikachu fainted

run round                   # nobody fainted: next round

pikachu_wins:
catch $t5, 80
cry $t5
catch $t5, 73
cry $t5
catch $t5, 75
cry $t5
catch $t5, 65
cry $t5
catch $t5, 67
cry $t5
catch $t5, 72
cry $t5
catch $t5, 85
cry $t5
catch $t5, 32
cry $t5
catch $t5, 87
cry $t5
catch $t5, 73
cry $t5
catch $t5, 78
cry $t5
catch $t5, 83
cry $t5
catch $t5, 10
cry $t5
shout $t4                   # print the number of rounds
rest

charmander_wins:
catch $t5, 67
cry $t5
catch $t5, 72
cry $t5
catch $t5, 65
cry $t5
catch $t5, 82
cry $t5
catch $t5, 77
cry $t5
catch $t5, 65
cry $t5
catch $t5, 78
cry $t5
catch $t5, 68
cry $t5
catch $t5, 69
cry $t5
catch $t5, 82
cry $t5
catch $t5, 32
cry $t5
catch $t5, 87
cry $t5
catch $t5, 73
cry $t5
catch $t5, 78
cry $t5
catch $t5, 83
cry $t5
catch $t5, 10
cry $t5
shout $t4                   # print the number of rounds
rest
