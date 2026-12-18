#define _GNU_SOURCE
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <string.h>
#include <errno.h>
#include <sys/stat.h>

#define MAX_TABLE 4096
#define SHN_ABS 0xfff1

struct entry { char name[256]; uint64_t addr; int action; };

static struct entry table[MAX_TABLE];
static int ntab = 0;

static uint16_t rd16(const unsigned char *p){ return (uint16_t)(p[0] | (p[1]<<8)); }
static uint32_t rd32(const unsigned char *p){ return (uint32_t)p[0] | ((uint32_t)p[1]<<8) | ((uint32_t)p[2]<<16) | ((uint32_t)p[3]<<24); }
static uint64_t rd64(const unsigned char *p){ return (uint64_t)rd32(p) | ((uint64_t)rd32(p+4)<<32); }
static void wr16(unsigned char *p, uint16_t v){ p[0]=v; p[1]=v>>8; }
static void wr32(unsigned char *p, uint32_t v){ for(int i=0;i<4;i++) p[i]=(v>>(8*i))&0xff; }
static void wr64(unsigned char *p, uint64_t v){ for(int i=0;i<8;i++) p[i]=(v>>(8*i))&0xff; }
static uint64_t align8(uint64_t x){ return (x + 7ULL) & ~7ULL; }

struct sec { const char *name; uint32_t type; uint64_t off, size, addr; uint32_t link; int idx; };
static struct sec secs[256]; static int nsec=0;
static unsigned char *shstr; static size_t shstrlen;

static const char *secname(unsigned off){
    if (!shstr || off >= shstrlen) return "";
    return (const char *)(shstr + off);
}
static int find_sec(const char *name){
    for (int i=0;i<nsec;i++) if (strcmp(secs[i].name,name)==0) return i;
    return -1;
}

static int load_table(const char *path){
    FILE *f=fopen(path,"r"); if(!f){ perror("bind_table"); return -1; }
    char line[512];
    while(fgets(line,sizeof line,f)){
        char *p=line; while(*p==' '||*p=='\t') p++;
        if(*p=='\0'||*p=='\n'||*p=='#') continue;
        char nm[256], as[64]; int act;
        if(sscanf(p,"%255s %63s %d", nm, as, &act)!=3) continue;
        if(ntab>=MAX_TABLE){ fprintf(stderr,"too many table entries\n"); fclose(f); return -1; }
        strncpy(table[ntab].name,nm,255); table[ntab].name[255]=0;
        table[ntab].addr=strtoull(as,NULL,0);
        table[ntab].action=act;
        ntab++;
    }
    fclose(f); return 0;
}
static struct entry *lookup(const char *nm){
    for(int i=0;i<ntab;i++) if(strcmp(table[i].name,nm)==0) return &table[i];
    return NULL;
}

int main(int argc, char **argv){
    if (argc==3 && strcmp(argv[1],"--phle")==0){
        uint64_t kobj = strtoull(argv[2],NULL,0);
        uint64_t phle = kobj - 0x68ULL - 0xe00ULL + 0x108ULL;
        printf("0x%llx\n", (unsigned long long)phle);
        return 0;
    }
    if (argc < 6) {
        fprintf(stderr, "usage: %s <ko_in> <bind_table> <profile> <slide_hex> <ko_out> [pkl_short]\n", argv[0]);
        return 2;
    }
    const char *ko_in=argv[1], *tab_path=argv[2], *prof_path=argv[3], *slide_s=argv[4], *ko_out=argv[5];
    const char *pkl_short = (argc>6)?argv[6]:"/data/local/tmp/p99490";
    uint64_t slide = strtoull(slide_s,NULL,0);
    if (load_table(tab_path)) return 3;

    char release[256]={0};
    { FILE *f=fopen(prof_path,"r"); if(!f){ perror("profile"); return 3; } char line[512];
      while(fgets(line,sizeof line,f)){ if(strncmp(line,"release=",8)==0){ char *p=line+8; char *e=strpbrk(p,"\r\n"); if(e)*e=0; strncpy(release,p,255); break; } }
      fclose(f); }
    if(!release[0]){ fprintf(stderr,"no release= in profile\n"); return 3; }

    FILE *f=fopen(ko_in,"rb"); if(!f){ perror("ko_in"); return 3; }
    fseek(f,0,SEEK_END); size_t sz=ftell(f); fseek(f,0,SEEK_SET);
    unsigned char *buf=malloc(sz + 0x4000); if(!buf){ fprintf(stderr,"oom\n"); return 3; }
    if(fread(buf,1,sz,f)!=sz){ fprintf(stderr,"read ko failed\n"); return 3; } fclose(f);
    if(sz<64 || memcmp(buf,"\x7f""ELF",4)!=0){ fprintf(stderr,"not ELF\n"); return 3; }

    uint64_t e_shoff=rd64(buf+0x28); uint16_t e_shentsize=rd16(buf+0x3a), e_shnum=rd16(buf+0x3c), e_shstrndx=rd16(buf+0x3e);
    if(!e_shoff || e_shentsize<64 || e_shnum>200 || e_shstrndx>=e_shnum){ fprintf(stderr,"bad ELF sections\n"); return 4; }
    if(e_shoff + (uint64_t)e_shentsize*e_shnum > sz){ fprintf(stderr,"section table out of file\n"); return 4; }
    const unsigned char *shstr_h = buf + e_shoff + (uint64_t)e_shentsize*e_shstrndx;
    uint64_t shstr_off=rd64(shstr_h+0x18), shstr_size=rd64(shstr_h+0x20);
    if(shstr_off+shstr_size>sz){ fprintf(stderr,"bad shstrtab\n"); return 4; }
    shstr = buf + shstr_off; shstrlen = shstr_size;
    nsec=0;
    for(int i=0;i<e_shnum;i++){
        const unsigned char *h=buf + e_shoff + (uint64_t)i*e_shentsize;
        secs[i].name=secname(rd32(h));
        secs[i].type=rd32(h+4);
        secs[i].addr=rd64(h+0x10);
        secs[i].off=rd64(h+0x18);
        secs[i].size=rd64(h+0x20);
        secs[i].link=rd32(h+0x28);
        secs[i].idx=i;
    }
    nsec=e_shnum;

    int mi=find_sec(".modinfo"), si=find_sec(".symtab");
    if(mi<0){ fprintf(stderr,"no .modinfo\n"); return 4; }
    struct sec ms=secs[mi];
    if(ms.off+ms.size>sz){ fprintf(stderr,"bad .modinfo range\n"); return 4; }
    unsigned char *newmod=malloc(ms.size+1024); if(!newmod) return 3;
    size_t nm=0; int replaced=0; size_t i=0;
    while(i<ms.size){
        size_t j=i; while(j<ms.size && buf[ms.off+j]!=0) j++;
        size_t len=j-i;
        if(len>0){
            if(len>=9 && memcmp(buf+ms.off+i,"vermagic=",9)==0){
                nm += (size_t)snprintf((char*)newmod+nm, ms.size+1024-nm, "vermagic=%s SMP preempt mod_unload modversions aarch64", release);
                newmod[nm++]=0; replaced=1;
            } else {
                memcpy(newmod+nm, buf+ms.off+i, len); nm+=len; newmod[nm++]=0;
            }
        }
        i=j+1;
    }
    if(!replaced){
        nm += (size_t)snprintf((char*)newmod+nm, ms.size+1024-nm, "vermagic=%s SMP preempt mod_unload modversions aarch64", release);
        newmod[nm++]=0;
    }

    // Patch symbols in place (offsets in original area unchanged).
    if(si<0){ fprintf(stderr,"no .symtab\n"); return 4; }
    struct sec ssym=secs[si];
    if(ssym.link>=e_shnum || ssym.off+ssym.size>sz){ fprintf(stderr,"bad .symtab\n"); return 4; }
    struct sec sstr=secs[ssym.link];
    if(sstr.off+sstr.size>sz){ fprintf(stderr,"bad .strtab\n"); return 4; }
    size_t entsz = ssym.size? (ssym.size / (ssym.size/24? (ssym.size/24):1)) : 24; // not used
    size_t nent = ssym.size / 24;
    int patched=0, act0=0, unknown=0;
    char unknowns[2048]; size_t uo=0; unknowns[0]=0;
    for(size_t k=0;k<nent;k++){
        unsigned char *s=buf+ssym.off+k*24;
        uint32_t st_name=rd32(s);
        uint16_t st_shndx=rd16(s+6);
        if(st_shndx!=0 || st_name==0) continue;
        if(st_name>=sstr.size){ fprintf(stderr,"symbol name outside strtab\n"); return 4; }
        const char *nmstr=(const char *)(buf+sstr.off+st_name);
        if(nmstr[0]==0) continue;
        struct entry *e=lookup(nmstr);
        if(!e){
            unknown++;
            if(uo < sizeof(unknowns)-300) uo += (size_t)snprintf(unknowns+uo, sizeof(unknowns)-uo, "%s%s", uo?", ":"", nmstr);
            continue;
        }
        if(e->action==0){ act0++; continue; }
        wr16(s+6, SHN_ABS);
        wr64(s+8, e->addr + slide);
        patched++;
    }
    if(unknown){
        fprintf(stderr,"unsupported manager LKM (undefined symbols not in bind table): %s\n", unknowns);
        return 5;
    }

    // Replace packages.list path in place.
    const char *oldp="/data/system/packages.list";
    size_t oldlen=strlen(oldp)+1, newlen=strlen(pkl_short)+1;
    if(newlen>oldlen){ fprintf(stderr,"pkl path too long (%zu > %zu)\n", newlen-1, oldlen-1); return 6; }
    int found=0;
    for(size_t p=0; p + oldlen <= sz; p++){
        if(memcmp(buf+p, oldp, oldlen)==0){
            memset(buf+p, 0, oldlen);
            memcpy(buf+p, pkl_short, newlen-1);
            found=1; break;
        }
    }
    if(!found){ fprintf(stderr,"no packages.list path in KO\n"); return 6; }

    // Append new .modinfo and move section header table after it.
    uint64_t orig_sz=sz;
    uint64_t append_off=align8(orig_sz);
    uint64_t new_shoff=align8(append_off + nm);
    uint64_t new_sz=new_shoff + (uint64_t)e_shentsize*e_shnum;
    if(new_sz > sz + 0x4000 - 64){ fprintf(stderr,"modinfo too large\n"); return 3; }
    // zero padding from orig_sz to new_sz
    memset(buf+orig_sz, 0, new_sz-orig_sz);
    memcpy(buf+append_off, newmod, nm);
    memcpy(buf+new_shoff, buf+e_shoff, (size_t)e_shentsize*e_shnum);
    unsigned char *mh=buf+new_shoff + (uint64_t)mi*e_shentsize;
    wr64(mh+0x18, append_off);
    wr64(mh+0x20, nm);
    // e_shoff update
    wr64(buf+0x28, new_shoff);

    // Self-check before writing the result.
    for(size_t p=0; p + oldlen <= sz; p++){
        if(memcmp(buf+p, oldp, oldlen)==0){
            fprintf(stderr,"self-check failed: old packages.list path still present\n");
            return 8;
        }
    }
    {
        const unsigned char *sh2 = buf + new_shoff;
        int v_mod = -1, v_sym = -1;
        for(int i=0;i<e_shnum;i++){
            const unsigned char *h = sh2 + (uint64_t)i*e_shentsize;
            const char *nmh = secname(rd32(h));
            if(strcmp(nmh,".modinfo")==0) v_mod = i;
            if(strcmp(nmh,".symtab")==0) v_sym = i;
        }
        if(v_mod < 0 || v_sym < 0){
            fprintf(stderr,"self-check failed: missing .modinfo/.symtab\n");
            return 8;
        }
        const unsigned char *mh2 = sh2 + (uint64_t)v_mod*e_shentsize;
        if(rd64(mh2+0x18) != append_off || rd64(mh2+0x20) != nm){
            fprintf(stderr,"self-check failed: .modinfo header mismatch\n");
            return 8;
        }
        size_t rl = strlen(release);
        int vok = 0;
        for(size_t q=0; q + 9 + rl <= nm; q++){
            if(memcmp(buf+append_off+q,"vermagic=",9)==0 &&
               memcmp(buf+append_off+q+9,release,rl)==0){ vok = 1; break; }
        }
        if(!vok){
            fprintf(stderr,"self-check failed: vermagic missing\n");
            return 8;
        }
        printf("[verify] sections=%d symtab=present modinfo=%zu vermagic=ok old_pkl=gone\n", e_shnum, nm);
    }

    FILE *of=fopen(ko_out,"wb"); if(!of){ perror("ko_out"); return 7; }
    if(fwrite(buf,1,new_sz,of)!=new_sz){ perror("write"); return 7; } fclose(of);
    printf("[bind] patched=%d action0=%d unknown=0 rebound=%d modinfo=%zu->%zu shoff=%llu size=%llu\n", patched, act0, patched, ms.size, nm, (unsigned long long)new_shoff, (unsigned long long)new_sz);
    printf("[bind] out=%s slide=0x%llx\n", ko_out, (unsigned long long)slide);
    return 0;
}
