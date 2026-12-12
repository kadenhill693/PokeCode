# fib.asm - "Evolution chain": Fibonacci numbers stored in the PC Box,
# then read back in REVERSE order.  (Pokecode)
#
# The Fibonacci chain is 0, 1, 1, 2, 3, 5, 8, 13, 21, 34, ...
# (each number is the sum of the two before it).
#
# INPUT: one whole number n = how many chain members to make.
# OUTPUT: the first n members, printed from the LAST one back to the first,
#         one per line.  n = 0 or a negative n prints nothing.
#
# EXAMPLE: input 10  ->  34 21 13 8 5 3 2 1 1 0   (one per line)
#
# Note: values fit in 32 bits up to n = 47 (the 47th member, 1836311903, is the
# largest that fits). For n = 48 or more, values wrap around to negative
# numbers, because Pokecode arithmetic wraps silently.
#
# Registers (Party):
#   $t0 n               $t1 previous member   $t2 current member
#   $t3 loop counter    $t4 next member       $t5 value read back
#   $t7 pointer into the PC Box (an address, moves 4 bytes per member)
listen $t0                  # n
faint $t0, finish           # n = 0  -> nothing to do
weak $t0, finish            # n < 0  -> nothing to do
switch $t7, $gp             # pointer = start of the PC Box
catch $t1, 0                # previous = 0
catch $t2, 1                # current  = 1
switch $t3, $t0             # counter = n

store:                      # --- fill the PC Box ---
deposit $t1, 0($t7)         # Box[pointer] = previous
evolve $t4, $t1, $t2        # next = previous + current
switch $t1, $t2             # previous = current
switch $t2, $t4             # current = next
levelup $t7, 4              # pointer moves to the next slot (4 bytes)
levelup $t3, -1             # counter = counter - 1
alive $t3, store            # more members to make? repeat

switch $t3, $t0             # counter = n again

back:                       # --- read the PC Box backwards ---
levelup $t7, -4             # pointer moves back one slot
withdraw $t5, 0($t7)        # $t5 = Box[pointer]
shout $t5                   # print it
levelup $t3, -1             # counter = counter - 1
alive $t3, back             # more to print? repeat

finish:
rest
