#!/usr/bin/env perl
# Runs a command for at most a whole number of seconds, and ends it then, whatever it does with
# signals.
#
#   perl bin/limited.pl <seconds> <command> [<argument>...]
#
# The command runs as a child of this one, in a session of its own, with this one's standard input,
# output and error. It has no terminal, so it cannot stop to ask for anything there: a command that
# would ask fails instead, and git is told so (GIT_TERMINAL_PROMPT=0) to say why. This one waits,
# and when the seconds have passed sends the child's process group SIGTERM, then SIGKILL to whatever
# of it is left five seconds later, or as many as the limit if fewer. What the command does with a
# signal is its own, and gh, for one, ignores SIGALRM; so the limit is kept here, outside it, and
# whatever it started ends with it.
#
# Ends with the command's status, 128 and the signal's number when a signal ended it, and 124, with
# a line on standard error, when the limit ended it: a command ended so has no answer, and what it
# asked for is not known to have happened or not. An interrupt or SIGTERM sent to this one ends the
# group first.
use strict;
use warnings;
use POSIX ();

my ($seconds, @command) = @ARGV;
if (!defined $seconds || $seconds !~ /\A[1-9][0-9]*\z/ || !@command) {
    print STDERR "usage: bin/limited.pl <seconds> <command> [<argument>...]\n";
    exit 2;
}
my $grace = $seconds < 5 ? $seconds : 5;

$ENV{GIT_TERMINAL_PROMPT} = '0';
my $child = fork();
if (!defined $child) {
    print STDERR "cannot start $command[0]: $!\n";
    exit 127;
}
if ($child == 0) {
    POSIX::setsid();
    { no warnings 'exec'; exec { $command[0] } @command; }
    print STDERR "cannot run $command[0]: $!\n";
    POSIX::_exit(127);
}

my $reaped = 0;
my $status = 0;

sub reap {
    my ($flags) = @_;
    return 1 if $reaped;
    if (waitpid($child, $flags) == $child) {
        $status = $?;
        $reaped = 1;
    }
    return $reaped;
}

# SIGTERM to the group, a grace to end in, then SIGKILL to whatever of the group is left.
sub end_group {
    kill 'TERM', -$child;
    my $until = time + $grace;
    while (time < $until && !reap(POSIX::WNOHANG())) {
        select(undef, undef, undef, 0.1);
    }
    kill 'KILL', -$child;
    reap(0);
}

$SIG{INT} = sub { end_group(); exit 130 };
$SIG{TERM} = sub { end_group(); exit 143 };
my $ended = eval {
    local $SIG{ALRM} = sub { die "limit\n" };
    alarm $seconds;
    reap(0);
    alarm 0;
    1;
};
if (!$ended) {
    die $@ unless $@ eq "limit\n";
    end_group();
    print STDERR "$command[0] did not end within $seconds seconds, and was ended\n";
    exit 124;
}
exit(($status & 127) ? 128 + ($status & 127) : $status >> 8);
