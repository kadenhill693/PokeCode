# sum.asm - "Training montage": add 10 + 9 + ... + 1, put the total in the
# PC Box (memory at $gp), take it back out, and shout it.
# Expected output:  55
catch $t0, 0               # $t0 = total = 0
catch $t1, 10              # $t1 = counter = 10
loop:
evolve $t0, $t0, $t1       # total = total + counter
levelup $t1, -1            # counter = counter - 1
alive $t1, loop            # counter not zero yet? go around again
deposit $t0, 0($gp)        # PC Box slot 0 = total
withdraw $t2, 0($gp)       # $t2 = PC Box slot 0
shout $t2
rest
