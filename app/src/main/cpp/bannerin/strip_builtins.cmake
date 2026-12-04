# cmake -DAR=<llvm-ar> -DARCHIVE=<libbannerin_guest.a> -P strip_builtins.cmake
#
# The Rust staticlib carries its own copy of the compiler builtins (Rust objects named after the
# crate, plus compiler-rt C objects named "<16 hex>-<name>.o"). Remove them so the archive holds
# only bannerin_guest/bannerin_core objects (the same check bannerin/ci/build.sh makes).

if(NOT AR OR NOT ARCHIVE)
    message(FATAL_ERROR "strip_builtins.cmake: AR and ARCHIVE are required")
endif()

foreach(pass RANGE 1 20)
    execute_process(COMMAND "${AR}" t "${ARCHIVE}"
        OUTPUT_VARIABLE members RESULT_VARIABLE rc OUTPUT_STRIP_TRAILING_WHITESPACE)
    if(NOT rc EQUAL 0)
        message(FATAL_ERROR "bannerin: cannot list ${ARCHIVE}")
    endif()
    string(REPLACE "\n" ";" members "${members}")
    set(victims "")
    foreach(m IN LISTS members)
        if(m MATCHES "compiler_builtins" OR m MATCHES "^[0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f]-")
            list(APPEND victims "${m}")
        endif()
    endforeach()
    if(NOT victims)
        break()
    endif()
    execute_process(COMMAND "${AR}" d "${ARCHIVE}" ${victims} RESULT_VARIABLE rc)
    if(NOT rc EQUAL 0)
        message(FATAL_ERROR "bannerin: cannot strip builtins from ${ARCHIVE}")
    endif()
endforeach()

execute_process(COMMAND "${AR}" s "${ARCHIVE}")
execute_process(COMMAND "${AR}" t "${ARCHIVE}" OUTPUT_VARIABLE members OUTPUT_STRIP_TRAILING_WHITESPACE)
string(REPLACE "\n" ";" members "${members}")
foreach(m IN LISTS members)
    if(NOT m MATCHES "^bannerin_(guest|core)-")
        message(FATAL_ERROR "bannerin: unexpected archive member left in ${ARCHIVE}: ${m}")
    endif()
endforeach()
