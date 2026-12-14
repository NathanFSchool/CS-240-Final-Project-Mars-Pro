# Enter 41 in Run I/O. The program prints 42.
.text
.globl main
main:
    li $v0, 5
    syscall
    addiu $a0, $v0, 1
    li $v0, 1
    syscall
    li $v0, 10
    syscall
