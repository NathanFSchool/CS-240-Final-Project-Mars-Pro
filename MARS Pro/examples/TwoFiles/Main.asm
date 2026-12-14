# Open this file and Print.inc in separate MARS tabs.
# Run Main.asm. Its included helper prints 42.
.text
.globl main
main:
    li $a0, 42
    jal PrintNumber
    nop
    li $v0, 10
    syscall

.include "Print.inc"


