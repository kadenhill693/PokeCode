# larger.asm - read two numbers and print the larger one.
# Input (one per line): 7 then 12.   Expected output:  12
listen $t0                 # a
listen $t1                 # b
hurt $t2, $t0, $t1         # t2 = a - b
weak $t2, b_bigger         # negative means a < b
shout $t0                  # a >= b
rest
b_bigger:
shout $t1
rest
